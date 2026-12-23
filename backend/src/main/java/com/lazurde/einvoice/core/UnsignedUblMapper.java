package com.lazurde.einvoice.core;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamWriter;
import javax.xml.stream.XMLStreamException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import static com.lazurde.einvoice.core.InvoiceDtos.*;

/**
 * Draft UBL mapping for synthetic, standard, taxable outbound invoices.
 * Security extensions and regulatory validation are separate steps.
 */
public final class UnsignedUblMapper {
    private static final String CBC="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";
    private static final String CAC="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
    public record Party(String name,String vat,String street,String building,String additionalNumber,String district,String city,String postalCode,String region,String country) {
        public Party {
            for (String field : new String[]{name,vat,street,building,additionalNumber,district,city,postalCode,region,country})
                if(field==null || field.isBlank()) throw new IllegalArgumentException("Complete party details required");
        }
    }
    public record Identity(UUID uuid,long counter,String previousHash,LocalDate supplyDate,String paymentMeans) {
        public Identity {
            if(uuid==null || counter<1 || previousHash==null || previousHash.isBlank() || supplyDate==null || paymentMeans==null || paymentMeans.isBlank())
                throw new IllegalArgumentException("Invoice identity required");
        }
    }
    public record Options(boolean simplified,String originalNumber,String noteReason) {}
    private XMLStreamWriter w;
    private void a(String n) throws XMLStreamException {w.writeStartElement("cac",n,CAC);}
    private void end() throws XMLStreamException {w.writeEndElement();}
    private void b(String n,String v,String... attrs) throws XMLStreamException {
        w.writeStartElement("cbc",n,CBC);
        for(int i=0;i<attrs.length;i+=2)w.writeAttribute(attrs[i],attrs[i+1]);
        w.writeCharacters(v);end();
    }
    private static String decimal(BigDecimal n){return n.stripTrailingZeros().toPlainString();}
    private void amount(String n,BigDecimal v,String currency) throws XMLStreamException {b(n,v.toPlainString(),"currencyID",currency);}
    private void party(String role,Party p) throws XMLStreamException {
        a(role);a("Party");a("PostalAddress");
        b("StreetName",p.street());b("BuildingNumber",p.building());b("PlotIdentification",p.additionalNumber());b("CitySubdivisionName",p.district());
        b("CityName",p.city());b("PostalZone",p.postalCode());b("CountrySubentity",p.region());a("Country");b("IdentificationCode",p.country());end();end();
        a("PartyTaxScheme");b("CompanyID",p.vat());a("TaxScheme");b("ID","VAT");end();end();
        a("PartyLegalEntity");b("RegistrationName",p.name());end();end();end();
    }
    private void category(BigDecimal rate) throws XMLStreamException {
        b("ID","S");b("Percent",decimal(rate));a("TaxScheme");b("ID","VAT");end();
    }
    public synchronized String map(InvoiceView invoice,Party seller,Party buyer,Identity identity) {
        return map(invoice,seller,buyer,identity,new Options(false,null,null));
    }
    public synchronized String map(InvoiceView invoice,Party seller,Party buyer,Identity identity,Options options) {
        boolean note=!"INVOICE".equals(invoice.documentType());
        String code=switch(invoice.documentType()){case "INVOICE" -> "388";case "CREDIT_NOTE" -> "381";case "DEBIT_NOTE" -> "383";default -> throw new IllegalArgumentException("Unsupported document type");};
        if(note && (options.originalNumber()==null || options.originalNumber().isBlank() || options.noteReason()==null || options.noteReason().isBlank()))
            throw new IllegalArgumentException("Notes require an original number and reason");
        if(!"OUTBOUND".equals(invoice.direction())
            || !"SAR".equals(invoice.currency()) || !"SA".equals(seller.country())
            || invoice.lines().isEmpty() || invoice.lines().stream().anyMatch(l->!"S".equals(l.taxCategory()) || l.discount().signum()!=0)
            || invoice.taxes().stream().anyMatch(t->!"S".equals(t.taxCategory())))
            throw new IllegalArgumentException("Draft mapping supports standard outbound SAR invoices with taxable lines and no discounts");
        try {
            var out=new StringWriter();
            w=XMLOutputFactory.newFactory().createXMLStreamWriter(out);
            w.writeStartDocument("UTF-8","1.0");
            w.writeStartElement("","Invoice","urn:oasis:names:specification:ubl:schema:xsd:Invoice-2");
            w.writeDefaultNamespace("urn:oasis:names:specification:ubl:schema:xsd:Invoice-2");
            w.writeNamespace("cbc",CBC);w.writeNamespace("cac",CAC);
            w.writeNamespace("ext","urn:oasis:names:specification:ubl:schema:xsd:CommonExtensionComponents-2");
            w.writeNamespace("sig","urn:oasis:names:specification:ubl:schema:xsd:CommonSignatureComponents-2");
            w.writeNamespace("sac","urn:oasis:names:specification:ubl:schema:xsd:SignatureAggregateComponents-2");
            w.writeNamespace("sbc","urn:oasis:names:specification:ubl:schema:xsd:SignatureBasicComponents-2");
            w.writeNamespace("ds","http://www.w3.org/2000/09/xmldsig#");
            w.writeNamespace("xades","http://uri.etsi.org/01903/v1.3.2#");
            b("ProfileID","reporting:1.0");b("ID",invoice.sourceNumber());b("UUID",identity.uuid().toString());
            var time=invoice.issueTime().atOffset(ZoneOffset.UTC);
            b("IssueDate",time.toLocalDate().toString());
            b("IssueTime",time.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
            b("InvoiceTypeCode",code,"name",options.simplified()?"0200000":"0100000");
            b("DocumentCurrencyCode",invoice.currency());b("TaxCurrencyCode","SAR");
            if(note){a("BillingReference");a("InvoiceDocumentReference");b("ID",options.originalNumber());end();end();}
            a("AdditionalDocumentReference");b("ID","ICV");b("UUID",Long.toString(identity.counter()));end();
            a("AdditionalDocumentReference");b("ID","PIH");a("Attachment");
            b("EmbeddedDocumentBinaryObject",identity.previousHash(),"mimeCode","text/plain");end();end();
            party("AccountingSupplierParty",seller);party("AccountingCustomerParty",buyer);
            a("Delivery");b("ActualDeliveryDate",identity.supplyDate().toString());end();
            a("PaymentMeans");b("PaymentMeansCode",identity.paymentMeans());
            if(note)b("InstructionNote",options.noteReason());
            end();
            a("TaxTotal");amount("TaxAmount",invoice.taxTotal(),"SAR");end();
            a("TaxTotal");amount("TaxAmount",invoice.taxTotal(),"SAR");
            for(var tax:invoice.taxes()){
                a("TaxSubtotal");amount("TaxableAmount",tax.taxableAmount(),"SAR");amount("TaxAmount",tax.taxAmount(),"SAR");
                a("TaxCategory");category(tax.taxRate());end();end();
            }
            end();a("LegalMonetaryTotal");
            amount("LineExtensionAmount",invoice.subtotal(),"SAR");amount("TaxExclusiveAmount",invoice.subtotal(),"SAR");
            amount("TaxInclusiveAmount",invoice.grandTotal(),"SAR");amount("PayableAmount",invoice.grandTotal(),"SAR");end();
            for(var line:invoice.lines()){
                a("InvoiceLine");b("ID",Integer.toString(line.lineNumber()));
                b("InvoicedQuantity",decimal(line.quantity()),"unitCode",line.unitCode());
                amount("LineExtensionAmount",line.netAmount(),"SAR");
                a("TaxTotal");amount("TaxAmount",line.taxAmount(),"SAR");amount("RoundingAmount",line.grossAmount(),"SAR");end();
                a("Item");b("Name",line.description());a("ClassifiedTaxCategory");category(line.taxRate());end();end();
                a("Price");b("PriceAmount",decimal(line.unitPrice()),"currencyID","SAR");end();end();
            }
            end();w.writeEndDocument();w.close();return out.toString();
        } catch(XMLStreamException e){throw new IllegalStateException("Unable to write draft UBL",e);}
        finally {w=null;}
    }
}
