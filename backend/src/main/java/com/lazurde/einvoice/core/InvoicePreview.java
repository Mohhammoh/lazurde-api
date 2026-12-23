package com.lazurde.einvoice.core;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import java.awt.Font;
import java.awt.font.*;
import java.awt.geom.*;
import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import static com.lazurde.einvoice.core.InvoiceDtos.*;

/** Branded local receipt preview. It is explicitly not a regulatory invoice PDF. */
final class InvoicePreview {
    private static final float PAGE_WIDTH=595, MARGIN=42, RIGHT=553;
    private static final FontRenderContext CONTEXT=new FontRenderContext(null,true,true);
    private static final Font FONT=font();
    private static Font font(){
        try(var file=InvoicePreview.class.getResourceAsStream("/fonts/NotoSansArabic.ttf")){
            return Font.createFont(Font.TRUETYPE_FONT,file).deriveFont(10.5f);
        }catch(Exception e){throw new IllegalStateException("Preview font unavailable",e);}
    }
    private static void text(PDPageContentStream out,String value,float x,float y,float size) throws IOException {
        var layout=new TextLayout(value,FONT.deriveFont(size),CONTEXT);
        var transform=AffineTransform.getTranslateInstance(x,y);transform.scale(1,-1);
        var path=layout.getOutline(transform).getPathIterator(null,0.08);float[] point=new float[6];
        while(!path.isDone()){
            switch(path.currentSegment(point)){
                case PathIterator.SEG_MOVETO -> out.moveTo(point[0],point[1]);
                case PathIterator.SEG_LINETO -> out.lineTo(point[0],point[1]);
                case PathIterator.SEG_CLOSE -> out.closePath();
            } path.next();
        } out.fill();
    }
    private static byte[] qr(InvoiceView invoice) throws Exception {
        String value="Lazurde local receipt|id="+invoice.id()+"|source="+invoice.sourceNumber()+"|total="+invoice.grandTotal()+" "+invoice.currency()+"|status=NOT_VALIDATED";
        var matrix=new QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,180,180);
        var output=new ByteArrayOutputStream();MatrixToImageWriter.writeToStream(matrix,"PNG",output);return output.toByteArray();
    }
    private static void line(PDPageContentStream out,float x1,float y,float x2) throws IOException {
        out.moveTo(x1,y);out.lineTo(x2,y);out.stroke();
    }
    private static String money(BigDecimal value){return value.setScale(2,RoundingMode.HALF_UP).toPlainString();}
    static byte[] render(InvoiceView invoice){
        try(var doc=new PDDocument();var bytes=new ByteArrayOutputStream()){
            var page=new PDPage(PDRectangle.A4);doc.addPage(page);
            try(var out=new PDPageContentStream(doc,page)){
                var logo=PDImageXObject.createFromByteArray(doc,InvoicePreview.class.getResourceAsStream("/brand/lazurde-logo.png").readAllBytes(),"lazurde-logo");
                out.setNonStrokingColor(0.10f,0.11f,0.11f);
                text(out,"L’azurde Group",MARGIN,780,18);
                text(out,"E-Invoicing · Development workspace",MARGIN,758,9);
                text(out,"Synthetic local record · submissions disabled",MARGIN,742,8);
                out.setStrokingColor(0.73f,0.58f,0.28f);out.setLineWidth(1);
                out.addRect(390,738,163,72);out.stroke();
                out.drawImage(logo,405,753,138,46);
                out.setNonStrokingColor(0.10f,0.11f,0.11f);
                text(out,"RECEIPT",390,700,28);
                text(out,invoice.documentType()+" · "+invoice.sourceNumber(),390,678,9);
                text(out,"Receipt date / تاريخ الإيصال",390,658,8);
                text(out,invoice.issueTime().toString(),390,645,8);

                out.setNonStrokingColor(0.73f,0.58f,0.28f);out.addRect(MARGIN,610,511,2);out.fill();
                out.setNonStrokingColor(0.20f,0.21f,0.20f);
                text(out,"BILLED TO / مفوتر إلى",MARGIN,584,9);
                text(out,"Customer / العميل",MARGIN,562,8);
                text(out,invoice.customerId().toString(),MARGIN,545,9);
                text(out,"Entity / الكيان",315,562,8);
                text(out,invoice.entityId().toString(),315,545,8);
                text(out,"Branch / الفرع",315,528,8);
                text(out,invoice.branchId().toString(),315,511,8);
                text(out,"Direction / الاتجاه: "+invoice.direction()+" · Source / المصدر: "+invoice.sourceSystem(),MARGIN,500,8);
                text(out,"UUID: "+invoice.id(),MARGIN,486,7);

                float tableTop=455;
                out.setNonStrokingColor(0.10f,0.24f,0.20f);out.addRect(MARGIN,tableTop,511,28);out.fill();
                out.setNonStrokingColor(1,1,1);
                text(out,"QTY",MARGIN+10,tableTop+10,8);
                text(out,"DESCRIPTION / الوصف",MARGIN+54,tableTop+10,8);
                text(out,"UNIT PRICE",365,tableTop+10,8);
                text(out,"AMOUNT",474,tableTop+10,8);
                float y=tableTop-22;
                out.setNonStrokingColor(0.15f,0.16f,0.15f);
                for(var item:invoice.lines()){
                    text(out,item.quantity().stripTrailingZeros().toPlainString(),MARGIN+12,y,9);
                    text(out,item.description(),MARGIN+54,y,9);
                    text(out,money(item.unitPrice()),370,y,9);
                    text(out,money(item.grossAmount()),474,y,9);
                    text(out,"Discount "+money(item.discount())+" · VAT "+money(item.taxAmount())+" ("+item.taxRate().stripTrailingZeros()+"%)",MARGIN+54,y-14,7);
                    y-=37;
                }
                out.setStrokingColor(0.78f,0.76f,0.69f);out.setLineWidth(.8f);line(out,MARGIN,y+10,RIGHT);
                float totalsY=Math.max(175,y-18);
                out.setNonStrokingColor(0.15f,0.16f,0.15f);
                text(out,"Subtotal / المجموع الفرعي",330,totalsY,9);text(out,money(invoice.subtotal())+" "+invoice.currency(),474,totalsY,9);totalsY-=21;
                text(out,"VAT / الضريبة",330,totalsY,9);text(out,money(invoice.taxTotal())+" "+invoice.currency(),474,totalsY,9);totalsY-=29;
                out.setNonStrokingColor(0.93f,0.89f,0.79f);out.addRect(315,totalsY-12,238,34);out.fill();
                out.setNonStrokingColor(0.10f,0.24f,0.20f);
                text(out,"TOTAL / الإجمالي",328,totalsY,10);text(out,money(invoice.grandTotal())+" "+invoice.currency(),474,totalsY,10);

                var qr=PDImageXObject.createFromByteArray(doc,qr(invoice),"local-preview-qr");out.drawImage(qr,55,105,92,92);
                out.setNonStrokingColor(0.20f,0.21f,0.20f);
                text(out,"LOCAL PREVIEW QR",55,94,7);text(out,"NOT A TAX QR",65,82,7);
                text(out,"Notes / ملاحظات",190,155,9);
                text(out,"Thank you for your purchase. This receipt is a synthetic development preview.",190,137,8);
                text(out,"Regulatory status: NOT VALIDATED · Official tax submission is disabled.",190,122,8);
                out.setStrokingColor(0.73f,0.58f,0.28f);out.setLineWidth(1);line(out,MARGIN,57,RIGHT);
                out.setNonStrokingColor(0.20f,0.21f,0.20f);
                text(out,"L’azurde Group · Enterprise E-Invoicing",MARGIN,38,7.5f);
                text(out,"Preview generated locally · "+invoice.currency(),390,38,7.5f);
            }
            doc.save(bytes);return bytes.toByteArray();
        }catch(Exception e){throw new IllegalStateException("Unable to render invoice preview",e);}
    }
}
