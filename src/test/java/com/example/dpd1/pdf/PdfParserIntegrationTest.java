package com.example.dpd1.pdf;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.secmark.scrapper.BlobTriggerFunction;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfParserIntegrationTest {
    private static byte[] pdf(String text) throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(Document document=new Document(new PdfDocument(new PdfWriter(bytes)))) {
            document.add(new Paragraph(text));
        }
        return bytes.toByteArray();
    }
    @Test void readsUpstoxTemplateAndNormalizesFields() throws Exception {
        byte[] sample=pdf(
            "UCC Date (dd/mm/yyyy)\nName of First / Sole Holder TEST HOLDER\nName of Second Holder\nPAN ABCDE1234F");
        var parser=new BlobTriggerFunction();
        var result=parser.parseLocal("TEST_m.pdf",sample,"");
        var detailed=parser.parseLocalDetailed("TEST_m.pdf",sample,"");
        assertEquals(result,detailed.output(),"Local and scheduler output must match for identical inputs");
        assertTrue(detailed.rawFields().isArray());
        assertEquals("UpstoxModification",result.path("templateName").asText());
        assertEquals("Mobile Number",result.path("modificationType").asText());
        assertTrue(result.path("fields").toString().contains("TEST HOLDER"));
        assertFalse(result.has("rawFields"));
        assertEquals("NOT_CHECKED",result.path("photoVerificationStatus").asText());
    }
    @Test void rejectsUnknownTemplate() throws Exception {
        byte[] unknown=pdf("Unknown sample");
        assertThrows(IOException.class,()->new BlobTriggerFunction().parseLocal("unknown.pdf",unknown,""));
    }
    @Test void retainsGroupAndFieldWhenSeparatingValues() throws Exception {
        var fields=new ObjectMapper().readTree("""
          [{"group":"contact","name":"mobileNumber","oldValue":"123","newValue":"456","isModified":true},
           {"group":"common","name":"uccCode","oldValue":null,"newValue":"TEST01","isModified":false},
           {"group":"bank","name":"ifsc","oldValue":"TEST0000001","newValue":"TEST0000001","isModified":false},
           {"group":"contact","name":"emailID","oldValue":null,"newValue":"test@example.com","isModified":false}]
          """);
        var old=PdfParserStore.values(fields,"oldValue");
        var newer=PdfParserStore.values(fields,"newValue");
        assertEquals(1,old.size()); assertEquals(1,newer.size());
        assertEquals("contact",old.get(0).path("group").asText());
        assertEquals("123",old.get(0).path("value").asText());
        assertEquals("mobileNumber",newer.get(0).path("name").asText());
        assertEquals("456",newer.get(0).path("value").asText());
    }
}
