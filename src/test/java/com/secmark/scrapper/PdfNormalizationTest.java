package com.secmark.scrapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfNormalizationTest {
    private static JsonNode normalize(String name, String fields) throws Exception {
        JsonNode raw = new ObjectMapper().readTree("{\"templateName\":\"UpstoxModification\",\"fieldResults\":" + fields + "}");
        JsonNode original = raw.deepCopy();
        JsonNode result = PdfJsonNormalizer.toFieldArrayJson(raw, name, "");
        assertEquals(original, raw, "Raw extraction must remain intact");
        return result;
    }
    private static JsonNode field(JsonNode result, String name) {
        for (JsonNode field : result.path("fields")) if (name.equals(field.path("name").asText())) return field;
        return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
    }
    @Test void bankContentWinsOverGenericFilenameAndSharedCellDoesNotProduceMobile() throws Exception {
        var result = normalize("generic.pdf", """
          [{"fieldRole":"dpId","value":"12081800"},
           {"fieldRole":"clientId","value":"12345678"},
           {"fieldRole":"existingMobileNumber","value":"1234567890"},
           {"fieldRole":"bankExistingAccountNumber","value":"1234567890"},
           {"fieldRole":"bankNewAccountNumber","value":"12345678901234"},
           {"fieldRole":"bankExistingIfsc","value":"TEST0000001"},
           {"fieldRole":"bankNewIfsc","value":"TEST0000002"}]
          """);
        assertEquals("Bank Details",result.path("modificationType").asText());
        assertEquals("1208180012345678",field(result,"boId").path("newValue").asText());
        assertTrue(field(result,"dpId").isMissingNode());
        assertTrue(field(result,"clientId").isMissingNode());
        assertTrue(field(result,"mobileNumber").isMissingNode());
        assertTrue(field(result,"accountNumber").path("isModified").asBoolean());
        assertFalse(result.has("rawFields"));
    }
    @Test void independentMobileAndBankChangesAreBothRetained() throws Exception {
        var result = normalize("generic.pdf", """
          [{"fieldRole":"existingMobileNumber","value":"9123456789"},
           {"fieldRole":"newMobileNumber","value":"9987654321"},
           {"fieldRole":"bankExistingAccountNumber","value":"1234567890"},
           {"fieldRole":"bankNewAccountNumber","value":"12345678901234"}]
          """);
        assertEquals("Multiple Modifications",result.path("modificationType").asText());
        assertTrue(field(result,"mobileNumber").path("isModified").asBoolean());
        assertTrue(field(result,"accountNumber").path("isModified").asBoolean());
    }
    @Test void mobileAndEmailOnly() throws Exception {
        var result = normalize("generic.pdf", """
          [{"fieldRole":"existingMobileNumber","value":"9123456789"},
           {"fieldRole":"newMobileNumber","value":"9987654321"},
           {"fieldRole":"newEmailID","value":"example@example.com"}]
          """);
        assertEquals("Mobile & Email",result.path("modificationType").asText());
        assertTrue(field(result,"mobileNumber").path("isModified").asBoolean());
        assertFalse(field(result,"emailID").path("isModified").asBoolean());
    }
    @Test void fallbackDoesNotInventBoidOrModification() throws Exception {
        var result = normalize("generic.pdf", """
          [{"fieldRole":"dpId","value":"12081800"}, {"fieldRole":"clientId","value":"123"}]
          """);
        assertEquals("Account Modification",result.path("modificationType").asText());
        assertTrue(field(result,"boId").isMissingNode());
    }
    @Test void disabledPhotoVerificationIgnoresLegacyFailedStatus() throws Exception {
        String previous = System.getProperty("parser.external.enabled");
        try {
            System.setProperty("parser.external.enabled", "false");
            var result = normalize("generic.pdf", """
                [{"fieldName":"photo","value":"Failed","pageNumber":"0"}]
                """);
            assertFalse(result.path("externalChecksEnabled").asBoolean());
            assertEquals("NOT_CHECKED", result.path("photoVerificationStatus").asText());
        } finally {
            if (previous == null) System.clearProperty("parser.external.enabled");
            else System.setProperty("parser.external.enabled", previous);
        }
    }
}
