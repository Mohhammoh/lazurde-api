package com.lazurde.einvoice.core;

import org.junit.jupiter.api.Test;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.lazurde.einvoice.core.InvoiceDtos.*;

class UnsignedUblMapperTest {
    private static BigDecimal n(String s){return new BigDecimal(s);}
    @Test void mapsSyntheticInvoiceAndEscapesText() throws Exception {
        var line=new LineView(1,"Synthetic & test",n("2"),"PCE",n("100.00"),n("0"),"S",n("15"),n("200.00"),n("30.00"),n("230.00"));
        var tax=new TaxView("S",n("15"),n("200.00"),n("30.00"));
        var invoice=new InvoiceView(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),
            "INVOICE","OUTBOUND","TEST","SYNTH-001","SAR",n("200.00"),n("30.00"),n("230.00"),
            "ACCEPTED","NOT_VALIDATED",Instant.parse("2026-01-01T10:00:00Z"),Instant.parse("2026-01-01T10:00:00Z"),List.of(line),List.of(tax));
        var seller=new UnsignedUblMapper.Party("Synthetic Seller","300000000000003","Test Street","1234","5678","Test District","Riyadh","12345","Riyadh","SA");
        var buyer=new UnsignedUblMapper.Party("Synthetic Buyer","300000000000013","Test Street","1234","5678","Test District","Riyadh","12345","Riyadh","SA");
        var identity=new UnsignedUblMapper.Identity(UUID.randomUUID(),1,"NWZlY2ViNjZmZmM4NmYzOGQ5NTI3ODZjNmQ2OTZjNzljMmRiYzIzOWRkNGU5MWI0NjcyOWQ3M2EyN2ZiNTdlOQ==",java.time.LocalDate.parse("2026-01-01"),"10");
        var xml=new UnsignedUblMapper().map(invoice,seller,buyer,identity);
        var factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);
        var doc=factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        assertEquals("Invoice",doc.getDocumentElement().getLocalName());
        assertEquals("Synthetic & test",doc.getElementsByTagNameNS("*","Name").item(0).getTextContent());
        assertEquals("230.00",doc.getElementsByTagNameNS("*","PayableAmount").item(0).getTextContent());
        String destination=System.getenv("LAZURDE_UBL_FIXTURE_DIR");
        if(destination!=null) Files.writeString(Path.of(destination,"synthetic-standard-unsigned.xml"),xml);
        for(String type:List.of("INVOICE","CREDIT_NOTE","DEBIT_NOTE")){
            for(boolean simplified:List.of(false,true)){
                var variant=new InvoiceView(invoice.id(),invoice.entityId(),invoice.branchId(),invoice.customerId(),
                    type,invoice.direction(),invoice.sourceSystem(),invoice.sourceNumber(),invoice.currency(),
                    invoice.subtotal(),invoice.taxTotal(),invoice.grandTotal(),invoice.validationStatus(),
                    invoice.regulatoryStatus(),invoice.issueTime(),invoice.createdAt(),invoice.lines(),invoice.taxes());
                String mapped=new UnsignedUblMapper().map(variant,seller,buyer,identity,
                    new UnsignedUblMapper.Options(simplified,"SYNTH-ORIGINAL","Synthetic adjustment"));
                assertTrue(mapped.contains(simplified?"0200000":"0100000"));
                if(destination!=null) Files.writeString(Path.of(destination,type+"-"+(simplified?"simplified":"standard")+".xml"),mapped);
            }
        }
    }
}
