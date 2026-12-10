package com.example.dpd1.nominee;

import java.io.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;
import java.util.zip.ZipFile;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Reads the supplied single-sheet CDSL nominee registry .xlsx format.
 * No spreadsheet library is needed. BOIDs must be stored as text to avoid Excel rounding.
 */
public final class NomineeRegistryReader {
    private static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final long MAX_XML = 128L * 1024 * 1024;
    private static final int MAX_ROWS = 100_000;
    public record Nominee(int rowNumber, String boid, String nomineeName, String dob, String relationship) {}
    public static final class InvalidWorkbook extends IOException {
        public InvalidWorkbook(String message) { super(message); }
    }

    public List<Nominee> read(Path path) throws Exception {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            Document wb = xml(zip, "xl/workbook.xml");
            NodeList sheets = wb.getElementsByTagNameNS(NS, "sheet");
            if (sheets.getLength() != 1) throw new InvalidWorkbook("Expected exactly one worksheet");
            String rid = ((Element)sheets.item(0)).getAttributeNS(REL, "id");
            Document rels = xml(zip, "xl/_rels/workbook.xml.rels");
            String sheetPath = null;
            NodeList relationships = rels.getElementsByTagNameNS("*", "Relationship");
            for (int i=0; i<relationships.getLength(); i++) {
                Element r=(Element)relationships.item(i);
                if (rid.equals(r.getAttribute("Id")) && r.getAttribute("Type").endsWith("/worksheet")
                        && !"External".equalsIgnoreCase(r.getAttribute("TargetMode"))) {
                    String target=r.getAttribute("Target");
                    sheetPath=target.startsWith("/") ? target.substring(1) : "xl/"+target;
                    if (!sheetPath.matches("xl/worksheets/[A-Za-z0-9_.-]+\\.xml"))
                        throw new InvalidWorkbook("Unsupported worksheet path");
                }
            }
            if (sheetPath==null) throw new InvalidWorkbook("Worksheet not found");
            boolean date1904=false;
            NodeList pr=wb.getElementsByTagNameNS(NS,"workbookPr");
            if (pr.getLength()>0) {
                String value=((Element)pr.item(0)).getAttribute("date1904");
                date1904="1".equals(value)||"true".equalsIgnoreCase(value);
            }
            List<String> strings=new ArrayList<>();
            if (zip.getEntry("xl/sharedStrings.xml")!=null) {
                NodeList si=xml(zip,"xl/sharedStrings.xml").getElementsByTagNameNS(NS,"si");
                for(int i=0;i<si.getLength();i++) strings.add(textRuns((Element)si.item(i)));
            }
            Document sheet=xml(zip,sheetPath);
            NodeList rows=sheet.getElementsByTagNameNS(NS,"row");
            if(rows.getLength()>MAX_ROWS+1) throw new InvalidWorkbook("Worksheet exceeds supported row limit");
            Map<String,String> headers=new HashMap<>();
            List<Nominee> result=new ArrayList<>();
            Set<Integer> rowIds=new HashSet<>();
            boolean foundHeader=false;
            for(int i=0;i<rows.getLength();i++) {
                Element row=(Element)rows.item(i);
                int rn=Integer.parseInt(row.getAttribute("r"));
                if(rn<1||!rowIds.add(rn)) throw new InvalidWorkbook("Invalid worksheet row number");
                Map<String,Element> cells=new HashMap<>();
                NodeList cc=row.getElementsByTagNameNS(NS,"c");
                for(int j=0;j<cc.getLength();j++) {
                    Element c=(Element)cc.item(j);
                    cells.put(c.getAttribute("r").replaceFirst("[0-9]+$",""),c);
                }
                if(!foundHeader) {
                    for(var e:cells.entrySet()) {
                        String value=cell(e.getValue(),strings,rn);
                        if(value!=null && !value.isBlank()) headers.put(value.strip().toLowerCase(Locale.ROOT),e.getKey());
                    }
                    if(headers.isEmpty()) continue;
                    for(String h:List.of("boid","name of nominee","minor d.o.b.","nom. relationship desc"))
                        if(!headers.containsKey(h)) throw new InvalidWorkbook("Missing expected column: "+h);
                    foundHeader=true;
                    continue;
                }
                Element bc=cells.get(headers.get("boid"));
                String boid=cell(bc,strings,rn);
                String name=cell(cells.get(headers.get("name of nominee")),strings,rn);
                Element dc=cells.get(headers.get("minor d.o.b."));
                String rawDate=cell(dc,strings,rn);
                String relation=cell(cells.get(headers.get("nom. relationship desc")),strings,rn);
                if(blank(boid)&&blank(name)&&blank(rawDate)&&blank(relation)) {
                    boolean hasOther=false;
                    for(Element c:cells.values()) if(!blank(cell(c,strings,rn))) { hasOther=true; break; }
                    if(!hasOther) continue;
                }
                if(blank(boid)||!boid.matches("[0-9]{16}")||!Set.of("s","inlineStr","str").contains(bc.getAttribute("t")))
                    throw new InvalidWorkbook("Expected a text 16-digit BOID at Excel row "+rn);
                if(blank(name)||blank(relation)) throw new InvalidWorkbook("Missing nominee name or relationship at Excel row "+rn);
                result.add(new Nominee(rn,boid,name,convertDate(rawDate,date1904,rn),relation));
            }
            if(!foundHeader||result.isEmpty()) throw new InvalidWorkbook("No nominee records found");
            return List.copyOf(result);
        }
    }
    private static boolean blank(String s) { return s==null||s.isBlank(); }
    private static String cell(Element c,List<String> ss,int row) throws IOException {
        if(c==null) return null;
        if(c.getElementsByTagNameNS(NS,"f").getLength()>0) throw new InvalidWorkbook("Formula in input at Excel row "+row);
        String type=c.getAttribute("t");
        if("inlineStr".equals(type)) return textRuns(c);
        NodeList values=c.getElementsByTagNameNS(NS,"v");
        if(values.getLength()==0) return null;
        String v=values.item(0).getTextContent();
        if("s".equals(type)) {
            try { return ss.get(Integer.parseInt(v)); }
            catch(RuntimeException e) { throw new InvalidWorkbook("Invalid shared string at Excel row "+row); }
        }
        if("e".equals(type)||"b".equals(type)) throw new InvalidWorkbook("Unsupported cell at Excel row "+row);
        return v;
    }
    private static String textRuns(Element e) {
        StringBuilder out=new StringBuilder();
        NodeList t=e.getElementsByTagNameNS(NS,"t");
        for(int i=0;i<t.getLength();i++) out.append(t.item(i).getTextContent());
        return out.toString();
    }
    static String convertDate(String raw,boolean date1904,int row) throws IOException {
        if(blank(raw)) return null;
        String s=raw.strip();
        try {
            if(s.matches("[0-9]+(?:\\.[0-9]+)?")) {
                long serial=new BigDecimal(s).longValueExact();
                if(serial<0||serial>2_958_465||(!date1904&&serial==60)) throw new IllegalArgumentException();
                return (date1904?LocalDate.of(1904,1,1):LocalDate.of(1899,12,serial<60?31:30)).plusDays(serial).toString();
            }
            if(s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return LocalDate.parse(s).toString();
            return LocalDate.parse(s,DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT)).toString();
        } catch(RuntimeException e) { throw new InvalidWorkbook("Invalid nominee DOB at Excel row "+row); }
    }
    private static Document xml(ZipFile zip,String name) throws Exception {
        var entry=zip.getEntry(name);
        if(entry==null||entry.getSize()<0||entry.getSize()>MAX_XML) throw new InvalidWorkbook("Missing or oversized workbook XML part");
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
        f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
        f.setXIncludeAware(false); f.setExpandEntityReferences(false);
        try(InputStream in=zip.getInputStream(entry)) { return f.newDocumentBuilder().parse(in); }
    }
}
