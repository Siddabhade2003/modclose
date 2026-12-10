package com.example.dpd1.pdf;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.example.dpd1.status.FileStatusStore;
import com.secmark.scrapper.BlobTriggerFunction.LocalParseResult;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.springframework.stereotype.Service;

/** A PDF can lack a BOID; keep it by original filename, never fabricate identifiers. */
@Service
public final class PdfParserStore {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SQL = """
        INSERT INTO pdf_parser_result
        (file_name,content_sha256,boid,ucc,template_name,form_type,modification_type,pdf,pdf_old_value,pdf_new_value)
        VALUES (?,?,?,?,?,?,?,CAST(? AS JSON),CAST(? AS JSON),CAST(? AS JSON)) AS incoming
        ON DUPLICATE KEY UPDATE content_sha256=incoming.content_sha256,boid=incoming.boid,ucc=incoming.ucc,
        template_name=incoming.template_name,form_type=incoming.form_type,modification_type=incoming.modification_type,
        pdf=incoming.pdf,pdf_old_value=incoming.pdf_old_value,pdf_new_value=incoming.pdf_new_value
        """;

    public void save(String name, String hash, LocalParseResult parsed, FileStatusStore.Attempt attempt) throws Exception {
        JsonNode result = parsed.output();
        attempt.prepare(hash, 1);
        Connection c = attempt.connection();
        ArrayNode oldValues = values(result.path("fields"),"oldValue");
        ArrayNode newValues = values(result.path("fields"),"newValue");
        if (attempt.offset() == 1 && !hasCurrentResult(c, name, hash, result, oldValues, newValues)) {
            attempt.restartFromZero(); // Replayed PDFs can replace an older parser output with the same file hash.
        }
        if (attempt.offset() == 0) {
            JsonNode raw = parsed.rawFields();
            String boid = find(raw, "boId", "boid", "boAccountNumber", "boAccountNo");
            if (boid == null || !boid.matches("[0-9]{16}")) {
                String dp = find(raw,"dpId"), client = find(raw,"clientId");
                boid = dp != null && client != null && dp.matches("[0-9]{8}") && client.matches("[0-9]{8}") ? dp + client : null;
            }
            String ucc = find(raw,"uccCode","ucc");
            try (PreparedStatement p = c.prepareStatement(SQL)) {
                p.setString(1,name); p.setString(2,hash); p.setString(3,boid); p.setString(4,ucc);
                p.setString(5,result.path("templateName").asText()); p.setString(6,result.path("formType").asText());
                p.setString(7,result.path("modificationType").asText()); p.setString(8,JSON.writeValueAsString(result));
                p.setString(9,JSON.writeValueAsString(oldValues)); p.setString(10,JSON.writeValueAsString(newValues));
                p.executeUpdate();
            }
            attempt.advance(1); // commits the PDF and the checkpoint together
        }
        attempt.imported();
    }
    static boolean hasCurrentResult(Connection c, String name, String hash, JsonNode pdf,
                                    JsonNode oldValues, JsonNode newValues) throws SQLException, java.io.IOException {
        try (PreparedStatement p = c.prepareStatement(
                "SELECT pdf,pdf_old_value,pdf_new_value FROM pdf_parser_result WHERE file_name=? AND content_sha256=?")) {
            p.setString(1,name); p.setString(2,hash);
            try (ResultSet r=p.executeQuery()) {
                return r.next() && pdf.equals(JSON.readTree(r.getString(1)))
                        && oldValues.equals(JSON.readTree(r.getString(2)))
                        && newValues.equals(JSON.readTree(r.getString(3)));
            }
        }
    }
    static String find(JsonNode raw, String... roles) {
        for(String role:roles) for(JsonNode f:raw) {
            if(role.equalsIgnoreCase(f.path("fieldRole").asText(f.path("fieldName").asText()))) {
                String value=f.path("value").asText("").trim();
                if(!value.isBlank() && !value.equalsIgnoreCase("null")) return value;
            }
        }
        return null;
    }
    static ArrayNode values(JsonNode fields,String key) {
        ArrayNode out=JSON.createArrayNode();
        for(JsonNode f:fields) if(!"common".equals(f.path("group").asText())
                && f.path("isModified").asBoolean(false)
                && f.hasNonNull(key) && !f.path(key).asText().isBlank()) {
            var n=out.addObject(); n.put("group",f.path("group").asText()); n.put("name",f.path("name").asText()); n.set("value",f.get(key));
        }
        return out;
    }
}
