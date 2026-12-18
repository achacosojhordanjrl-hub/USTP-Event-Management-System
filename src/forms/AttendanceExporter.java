package forms;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Dependency-free XLSX and PDF export for the attendance table. */
public final class AttendanceExporter {
    private AttendanceExporter() {}
    public static void xlsx(File file, String[] headers, List<String[]> rows) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            put(z,"[Content_Types].xml","<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
            put(z,"_rels/.rels","<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            put(z,"xl/workbook.xml","<?xml version=\"1.0\" encoding=\"UTF-8\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Attendance\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            put(z,"xl/_rels/workbook.xml.rels","<?xml version=\"1.0\" encoding=\"UTF-8\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>");
            StringBuilder x=new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
            row(x,1,headers); int n=2; for(String[] r:rows) row(x,n++,r); x.append("</sheetData></worksheet>"); put(z,"xl/worksheets/sheet1.xml",x.toString());
        }
    }
    private static void row(StringBuilder x,int n,String[] cells){x.append("<row r=\"").append(n).append("\">");for(int i=0;i<cells.length;i++){x.append("<c r=\"").append(col(i+1)).append(n).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">").append(xml(cells[i])).append("</t></is></c>");}x.append("</row>");}
    private static String col(int n){String s="";while(n>0){int r=(n-1)%26;s=(char)('A'+r)+s;n=(n-1)/26;}return s;}
    private static String xml(String s){if(s==null)return "";return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
    private static void put(ZipOutputStream z,String name,String text)throws IOException{z.putNextEntry(new ZipEntry(name));z.write(text.getBytes(StandardCharsets.UTF_8));z.closeEntry();}

    public static void pdf(File file,String[] headers,List<String[]> rows)throws IOException{
        // Plain black-and-white attendance table: no colored bands, fills, or decorative styling.
        final float pageW=842, pageH=595, left=30, right=30, top=550, bottom=38;
        final float tableW=pageW-left-right;
        float[] weights=new float[headers.length]; float total=0;
        for(int i=0;i<headers.length;i++){
            String h=headers[i].toLowerCase(Locale.ROOT);
            weights[i]=h.contains("name")?1.55f:h.contains("date")?1.45f:h.contains("event")?1.35f:h.contains("student")?1.0f:h.contains("program")?0.85f:h.contains("section")?0.7f:0.8f;
            total+=weights[i];
        }
        float[] widths=new float[headers.length];
        for(int i=0;i<headers.length;i++) widths[i]=tableW*weights[i]/total;

        List<String> pages=new ArrayList<>(); int rowIndex=0;
        do {
            StringBuilder page=new StringBuilder();
            pdfText(page,left,574,13,"USTP JASAAN - ATTENDANCE RECORD",true);
            pdfText(page,left,558,8,"Present students only",false);
            float y=top; float headerH=25;
            // Simple unfilled header row with thin black grid lines.
            page.append("0 G 0.6 w ").append(left).append(' ').append(y).append(" m ").append(left+tableW).append(' ').append(y).append(" l S\n");
            float x=left;
            for(int c=0;c<headers.length;c++){
                pdfCellText(page,headers[c],x+4,y-16,widths[c]-8,8,true);
                page.append("0 G 0.6 w ").append(x).append(' ').append(y).append(" m ").append(x).append(' ').append(y-headerH).append(" l S\n");
                x+=widths[c];
            }
            page.append("0 G 0.6 w ").append(left+tableW).append(' ').append(y).append(" m ").append(left+tableW).append(' ').append(y-headerH).append(" l S\n");
            y-=headerH; page.append("0 G 0.6 w ").append(left).append(' ').append(y).append(" m ").append(left+tableW).append(' ').append(y).append(" l S\n");
            if(rows.isEmpty()){
                pdfCellText(page,"No students with Present attendance.",left+5,y-16,tableW-10,8,false);
                y-=25;
            } else {
                while(rowIndex<rows.size()){
                    String[] row=rows.get(rowIndex); List<List<String>> wrapped=new ArrayList<>(); int maxLines=1;
                    for(int c=0;c<headers.length;c++){
                        String value=c<row.length?row[c]:"";
                        List<String> lines=wrapPdf(value,Math.max(8,(int)((widths[c]-8)/4.0f)));
                        wrapped.add(lines); maxLines=Math.max(maxLines,lines.size());
                    }
                    float rowH=Math.max(22,maxLines*10+8);
                    if(y-rowH<bottom) break;
                    x=left;
                    for(int c=0;c<headers.length;c++){
                        float ty=y-13;
                        for(String line:wrapped.get(c)){pdfCellText(page,line,x+4,ty,widths[c]-8,7,false);ty-=10;}
                        page.append("0 G 0.5 w ").append(x).append(' ').append(y).append(" m ").append(x).append(' ').append(y-rowH).append(" l S\n");
                        x+=widths[c];
                    }
                    page.append("0 G 0.5 w ").append(left+tableW).append(' ').append(y).append(" m ").append(left+tableW).append(' ').append(y-rowH).append(" l S\n");
                    y-=rowH; page.append("0 G 0.5 w ").append(left).append(' ').append(y).append(" m ").append(left+tableW).append(' ').append(y).append(" l S\n");
                    rowIndex++;
                }
            }
            pdfText(page,left,bottom-14,7,"Total present: "+rows.size(),false);
            pages.add(page.toString());
        } while(rowIndex<rows.size());

        try(OutputStream out=new FileOutputStream(file)){
            List<byte[]> objects=new ArrayList<>(); int pageCount=pages.size(); int fontId=3+pageCount*2; StringBuilder kids=new StringBuilder();
            for(int i=0;i<pageCount;i++) kids.append(3+i*2).append(" 0 R ");
            objects.add(bytes("<< /Type /Catalog /Pages 2 0 R >>"));
            objects.add(bytes("<< /Type /Pages /Kids ["+kids+"] /Count "+pageCount+" >>"));
            for(int i=0;i<pageCount;i++){
                int pageId=3+i*2, streamId=pageId+1; byte[] stream=bytes(pages.get(i));
                objects.add(bytes("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 842 595] /Resources << /Font << /F1 "+fontId+" 0 R >> >> /Contents "+streamId+" 0 R >>"));
                objects.add(concat(bytes("<< /Length "+stream.length+" >>\nstream\n"),stream,bytes("\nendstream")));
            }
            objects.add(bytes("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"));
            ByteArrayOutputStream b=new ByteArrayOutputStream(); b.write(bytes("%PDF-1.4\n")); List<Integer> offsets=new ArrayList<>(); offsets.add(0);
            for(int i=0;i<objects.size();i++){offsets.add(b.size());b.write(bytes((i+1)+" 0 obj\n"));b.write(objects.get(i));b.write(bytes("\nendobj\n"));}
            int xref=b.size(); b.write(bytes("xref\n0 "+(objects.size()+1)+"\n0000000000 65535 f \n"));
            for(int i=1;i<offsets.size();i++) b.write(bytes(String.format(Locale.ROOT,"%010d 00000 n \n",offsets.get(i))));
            b.write(bytes("trailer << /Size "+(objects.size()+1)+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF")); b.writeTo(out);
        }
    }
    private static List<String> wrapPdf(String value,int maxChars){
        List<String> out=new ArrayList<>();String text=value==null?"":value.replace('\n',' ').replace('\r',' ').trim();
        if(text.isEmpty()){out.add("");return out;}
        while(text.length()>maxChars){int cut=text.lastIndexOf(' ',maxChars);if(cut<1)cut=maxChars;out.add(text.substring(0,cut));text=text.substring(cut).trim();}
        out.add(text);return out;
    }
    private static void pdfText(StringBuilder b,float x,float y,int size,String text,boolean bold){
        b.append("BT /F1 ").append(size).append(" Tf ").append(x).append(' ').append(y).append(" Td (").append(pdfEscape(text)).append(") Tj ET\n");
    }
    private static void pdfCellText(StringBuilder b,String text,float x,float y,float maxWidth,int size,boolean bold){
        String t=text==null?"":text;
        int max=Math.max(1,(int)(maxWidth/(size*0.52f)));
        if(t.length()>max)t=t.substring(0,Math.max(1,max-1))+".";
        b.append("BT /F1 ").append(size).append(" Tf ").append(x).append(' ').append(y).append(" Td (").append(pdfEscape(t)).append(") Tj ET\n");
    }
    private static void pdfRect(StringBuilder b,float x,float y,float w,float h,float r,float g,float bl,boolean fill){
        b.append(r).append(' ').append(g).append(' ').append(bl).append(" rg ").append(x).append(' ').append(y).append(' ').append(w).append(' ').append(h).append(" re f\n");
    }
    private static void pdfLine(StringBuilder b,float x1,float y1,float x2,float y2){b.append("0.72 G 0.5 w ").append(x1).append(' ').append(y1).append(" m ").append(x2).append(' ').append(y2).append(" l S\n");}
    private static String pdfEscape(String s){return s.replace("\\","\\\\").replace("(","\\(").replace(")","\\)").replace("\r"," ").replace("\n"," ");}
    private static byte[] bytes(String s){return s.getBytes(StandardCharsets.ISO_8859_1);}private static byte[] concat(byte[]a,byte[]b,byte[]c){byte[]r=new byte[a.length+b.length+c.length];System.arraycopy(a,0,r,0,a.length);System.arraycopy(b,0,r,a.length,b.length);System.arraycopy(c,0,r,a.length+b.length,c.length);return r;}
}
