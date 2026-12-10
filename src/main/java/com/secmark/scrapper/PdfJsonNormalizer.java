package com.secmark.scrapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Converts extracted fields into the existing broker-specific JSON contract. */
final class PdfJsonNormalizer {
    private PdfJsonNormalizer() { }

    /** Convert parser results to the stable grouped old/new field format for every local form. */
    static JsonNode toFieldArrayJson(JsonNode parsed, String fileName, String sourceFolder) {
        // Preserve original extraction data separately; normalize a working copy only.
        JsonNode working = parsed.deepCopy();
        if ("UpstoxModification".equals(working.path("templateName").asText())) {
            removeAmbiguousUpstoxMobile(working.path("fieldResults"));
        }
        com.fasterxml.jackson.databind.node.ObjectNode normalized =
                (com.fasterxml.jackson.databind.node.ObjectNode) buildFieldArrayJson(working, fileName, sourceFolder);
        normalizeBoId(normalized.path("fields"), working.path("fieldResults"));
        applyTemplateOutputNames(normalized, working.path("fieldResults"));
        normalized.put("templateName", working.path("templateName").asText(""));
        boolean externalChecksEnabled = Boolean.getBoolean("parser.external.enabled");
        normalized.put("externalChecksEnabled", externalChecksEnabled);
        String photo = firstFieldText(working.path("fieldResults"), "photo");
        // Never report a failed verification when external checks were disabled.
        normalized.put("photoVerificationStatus", !externalChecksEnabled || StringUtils.isBlank(photo)
                ? "NOT_CHECKED" : photo);
        return normalized;
    }

    private static void removeAmbiguousUpstoxMobile(JsonNode fields) {
        if (!(fields instanceof com.fasterxml.jackson.databind.node.ArrayNode array)) return;
        String existingAccount = firstFieldText(fields, "bankExistingAccountNumber");
        String newAccount = firstFieldText(fields, "bankNewAccountNumber");
        for (int i = array.size() - 1; i >= 0; i--) {
            JsonNode f = array.get(i);
            String role = f.path("fieldRole").asText(f.path("fieldName").asText(""));
            String value = f.path("value").asText("").trim();
            if (("existingMobileNumber".equals(role) && existingAccount != null && existingAccount.equals(value))
                    || ("newMobileNumber".equals(role) && newAccount != null && newAccount.equals(value))) {
                array.remove(i);
            }
        }
    }

    /** Replace split CDSL identifiers only when a valid full BOID can be established. */
    private static void normalizeBoId(JsonNode outputFields, JsonNode rawFields) {
        if (!(outputFields instanceof com.fasterxml.jackson.databind.node.ArrayNode array)) return;
        String boId = firstFieldText(rawFields, "boId");
        if (boId == null || !boId.matches("[0-9]{16}")) {
            String dp = firstFieldText(rawFields, "dpId");
            String client = firstFieldText(rawFields, "clientId");
            if (dp == null || client == null || !dp.matches("[0-9]{8}") || !client.matches("[0-9]{8}")) return;
            boId = dp + client;
        }
        for (int i = array.size() - 1; i >= 0; i--) {
            JsonNode f = array.get(i);
            if ("common".equals(f.path("group").asText())
                    && Set.of("boId", "dpId", "clientId").contains(f.path("name").asText())) array.remove(i);
        }
        addField(array, "common", "boId", null, boId);
    }

    private static boolean hasNewEvidence(JsonNode fields, String oldRole, String newRole) {
        String oldValue = firstFieldText(fields, oldRole);
        String newValue = firstFieldText(fields, newRole);
        return newValue != null && !newValue.equals(oldValue);
    }

    /** Infer only from extracted new/changed values, not from labels printed on blank forms. */
    private static String inferUpstoxContentType(JsonNode fields) {
        List<String> types = new ArrayList<>();
        if (hasNewEvidence(fields, "bankExistingAccountNumber", "bankNewAccountNumber")
                || hasNewEvidence(fields, "bankExistingIfsc", "bankNewIfsc")
                || hasNewEvidence(fields, "bankExistingName", "bankNewName")
                || hasNewEvidence(fields, "bankExistingAddress", "bankNewAddress")) types.add("Bank Details");
        if (hasNewEvidence(fields, "existingMobileNumber", "newMobileNumber")) types.add("Mobile Number");
        if (hasNewEvidence(fields, "existingEmailID", "newEmailID")) types.add("Email ID");
        boolean address = false;
        for (String prefix : List.of("correspondence", "permanent")) {
            for (String suffix : List.of("AddressLine1", "AddressLine2", "AddressLine3", "City", "State", "Country", "PinCode")) {
                if (hasNewEvidence(fields, prefix + "Existing" + suffix, prefix + "New" + suffix)) address = true;
            }
        }
        if (address) types.add("Correspondence & Permanent Address");
        if (types.isEmpty()) return null;
        if (types.size() == 1) return types.get(0);
        if (types.size() == 2 && types.contains("Mobile Number") && types.contains("Email ID")) return "Mobile & Email";
        return "Multiple Modifications";
    }

    private static void applyTemplateOutputNames(JsonNode output, JsonNode sourceFields) {
        if (!(output instanceof com.fasterxml.jackson.databind.node.ObjectNode outputObject)
                || !output.path("fields").isArray()) return;
        Map<String, String> configuredNames = new HashMap<>();
        for (JsonNode source : sourceFields) {
            String group = source.path("outputGroup").asText("");
            String field = source.path("outputField").asText("");
            String outputName = source.path("outputName").asText("");
            if (!group.isBlank() && !field.isBlank() && !outputName.isBlank()) {
                configuredNames.put(group + "\u0000" + field, outputName);
            }
        }
        JsonNode outputFields = outputObject.path("fields");
        for (JsonNode outputField : outputFields) {
            if (outputField instanceof com.fasterxml.jackson.databind.node.ObjectNode fieldObject) {
                String key = fieldObject.path("group").asText("") + "\u0000"
                        + fieldObject.path("name").asText("");
                String configuredName = configuredNames.get(key);
                if (configuredName != null) fieldObject.put("name", configuredName);
            }
        }
    }

    private static JsonNode buildFieldArrayJson(JsonNode parsed, String fileName, String sourceFolder) {
        ObjectMapper mapper = new ObjectMapper();
        com.fasterxml.jackson.databind.node.ObjectNode output = mapper.createObjectNode();
        output.put("sourceFile", fileName);
        String template = parsed.path("templateName").asText("");
        String formType = "NuvamaDDPI".equals(template) ? "Nuvama DDPI"
                : "NuvamaNomination".equals(template) ? "Nuvama nomination form"
                : "BajajNomination".equals(template) ? "Bajaj nomination form"
                : "FyersAccountClosureForm".equals(template) ? "Account Closure Form"
                : template.startsWith("Bajaj") ? "Bajaj account modification"
                : template.startsWith("Nuvama") ? "Nuvama account modification"
                : template.startsWith("Upstox") ? "Upstox account modification" : template;
        output.put("formType", formType);
        String modificationType = inferModificationType(fileName, parsed, sourceFolder);
        output.put("modificationType", modificationType);
        JsonNode fields = parsed.path("fieldResults");
        com.fasterxml.jackson.databind.node.ArrayNode outputFields = output.putArray("fields");
        if (!parsed.path("errorMessage").isMissingNode()) {
            output.set("errorMessage", parsed.path("errorMessage"));
            return output;
        }
        if ("NuvamaDDPI".equals(template)) {
            addFieldIfPresent(outputFields, "common", "eSignPresent",
                    firstFieldText(fields, "eSignPresent"));
            String dpId = firstFieldText(fields, "dpId");
            String clientId = firstFieldText(fields, "clientId");
            String boId = dpId == null || clientId == null ? null : dpId + clientId;
            addFieldIfPresent(outputFields, "common", "boId", boId);
            addFieldIfPresent(outputFields, "common", "uccCode", firstFieldText(fields, "uccCode"));
            addFieldIfPresent(outputFields, "common", "holderName", firstFieldText(fields, "holderName"));
            addFieldIfPresent(outputFields, "common", "esignNameTransfer",
                    normalizeNuvamaDdpiSigner(firstFieldText(fields, "esignNameTransfer"), firstFieldText(fields, "holderName")));
            addFieldIfPresent(outputFields, "common", "esigndateTransfer",
                    normalizeClosureDate(firstFieldText(fields, "esigndateTransfer")));
            addFieldIfPresent(outputFields, "common", "esignNamePledging",
                    normalizeNuvamaDdpiSigner(firstFieldText(fields, "esignNamePledging"), firstFieldText(fields, "holderName")));
            addFieldIfPresent(outputFields, "common", "esigndatePledging",
                    normalizeClosureDate(firstFieldText(fields, "esigndatePledging")));
            addFieldIfPresent(outputFields, "common", "esignNameMutualFund",
                    normalizeNuvamaDdpiSigner(firstFieldText(fields, "esignNameMutualFund"), firstFieldText(fields, "holderName")));
            addFieldIfPresent(outputFields, "common", "esigndateMutualFund",
                    normalizeClosureDate(firstFieldText(fields, "esigndateMutualFund")));
            addFieldIfPresent(outputFields, "common", "esignNameTendering",
                    normalizeNuvamaDdpiSigner(firstFieldText(fields, "esignNameTendering"), firstFieldText(fields, "holderName")));
            addFieldIfPresent(outputFields, "common", "esigndateTendering",
                    normalizeClosureDate(firstFieldText(fields, "esigndateTendering")));
            return output;
        }
        if ("NuvamaNomination".equals(template)) {
            addFieldIfPresent(outputFields, "common", "nominationDate",
                    normalizeNominationDate(firstFieldText(fields, "nominationDate")));
            addFieldIfPresent(outputFields, "common", "uccCode", firstFieldText(fields, "uccCode"));
            String dpId = firstFieldText(fields, "dpId");
            if (dpId == null) dpId = firstFieldText(fields, "dpIdAlternate");
            addFieldIfPresent(outputFields, "common", "dpId",
                    normalizeNuvamaDpId(dpId));
            addFieldIfPresent(outputFields, "common", "clientId", firstFieldText(fields, "clientId"));
            String holderName = firstFieldText(fields, "firstHolderName");
            if (holderName == null) holderName = firstFieldText(fields, "firstHolderNameAlternate");
            addFieldIfPresent(outputFields, "common", "holderName", holderName);
            addFieldIfPresent(outputFields, "common", "secondHolderName", firstFieldText(fields, "secondHolderName"));
            addFieldIfPresent(outputFields, "common", "thirdHolderName", firstFieldText(fields, "thirdHolderName"));
            for (int nominee = 1; nominee <= 3; nominee++) {
                String prefix = "nominee" + nominee;
                addFieldIfPresent(outputFields, "nomination", prefix + "Name",
                        firstFieldText(fields, prefix + "Name"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Relationship",
                        firstFieldText(fields, prefix + "Relationship"));
                addFieldIfPresent(outputFields, "nomination", prefix + "SharePercentage",
                        firstFieldText(fields, prefix + "SharePercentage"));
                String dobText = firstFieldText(fields, prefix + "DobText");
                String dateOfBirth = dobText == null
                        ? firstFieldText(fields, prefix + "DateOfBirth")
                        : normalizeNomineeDateOfBirth(dobText);
                addFieldIfPresent(outputFields, "nomination", prefix + "DateOfBirth", dateOfBirth);
                addFieldIfPresent(outputFields, "nomination", prefix + "Mobile",
                        firstFieldText(fields, prefix + "Mobile"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Email",
                        firstFieldText(fields, prefix + "Email"));
            }
            return output;
        }
        if ("BajajNomination".equals(template)) {
            addFieldIfPresent(outputFields, "common", "nominationDate",
                    firstFieldText(fields, "nominationDate"));
            addFieldIfPresent(outputFields, "common", "uccCode", firstFieldText(fields, "uccCode"));
            addFieldIfPresent(outputFields, "common", "dpId", firstFieldText(fields, "dpId"));
            addFieldIfPresent(outputFields, "common", "clientId", firstFieldText(fields, "clientId"));
            addFieldIfPresent(outputFields, "common", "holderName", firstFieldText(fields, "holderName"));
            addFieldIfPresent(outputFields, "common", "eSignPresent", firstFieldText(fields, "eSignPresent"));
            for (int nominee = 1; nominee <= 3; nominee++) {
                String prefix = "nominee" + nominee;
                addFieldIfPresent(outputFields, "nomination", prefix + "Name",
                        firstFieldText(fields, prefix + "Name"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Relationship",
                        firstFieldText(fields, prefix + "Relationship"));
                addFieldIfPresent(outputFields, "nomination", prefix + "SharePercentage",
                        firstFieldText(fields, prefix + "SharePercentage"));
                addFieldIfPresent(outputFields, "nomination", prefix + "DateOfBirth",
                        firstFieldText(fields, prefix + "DateOfBirth"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Mobile",
                        firstFieldText(fields, prefix + "Mobile"));
                addFieldIfPresent(outputFields, "nomination", prefix + "Email",
                        firstFieldText(fields, prefix + "Email"));
            }
            return output;
        }
        if ("Account Closure Form".equals(template) || "FyersAccountClosureForm".equals(template)) {
            if (!"FyersAccountClosureForm".equals(template)) {
                addField(outputFields, "common", "uccCode", null, firstFieldText(fields, "uccCode"));
            }
            addField(outputFields, "common", "dpId", null, firstFieldText(fields, "dpId"));
            addField(outputFields, "common", "clientId", null, firstFieldText(fields, "clientId"));
            addField(outputFields, "common", "holderName", null, combineHolderNames(fields));
            addField(outputFields, "common", "correspondenceAddress", null,
                    firstFieldText(fields, "correspondenceAddress"));
            if ("FyersAccountClosureForm".equals(template)) {
                addField(outputFields, "common", "city", null,
                        firstFieldText(fields, "correspondenceCity"));
                addField(outputFields, "common", "state", null,
                        firstFieldText(fields, "correspondenceState"));
                addField(outputFields, "common", "pincode", null,
                        firstFieldText(fields, "correspondencePinCode"));
            }
            String closureReason = firstFieldText(fields, "closureReason");
            if (closureReason != null) closureReason = closureReason.replaceAll("\\s+", " ").trim();
            addField(outputFields, "common", "closureReason", null, closureReason);
            if ("FyersAccountClosureForm".equals(template)) {
                addField(outputFields, "common", "esignName", null, firstFieldText(fields, "eSignName"));
                addField(outputFields, "common", "esignDate", null,
                        normalizeClosureDate(firstFieldText(fields, "eSignDate")));
            } else if ("Account Closure Form".equals(template)) {
                addField(outputFields, "common", "eSignPresent", null, isClosureESignValid(fields));
                addField(outputFields, "common", "esignName", null, firstFieldText(fields, "eSignName"));
                addField(outputFields, "common", "esignDate", null,
                        normalizeClosureDate(firstFieldText(fields, "eSignDate")));
            }
            return output;
        }
        Set<String> consumed = new java.util.HashSet<>();
        String[] commonFields = template.startsWith("Bajaj")
                ? new String[]{"eSignPresent", "boId", "uccCode", "dpId", "clientId", "pan",
                "name", "holderName", "eSignDate", "modificationDate"}
                : template.startsWith("Upstox")
                ? new String[]{"eSignPresent", "boId", "uccCode", "dpId", "clientId", "pan",
                "name", "eSignDate", "esignName", "esignDate", "modificationDate"}
                : new String[]{"eSignPresent", "boId", "uccCode", "name", "eSignDate", "modificationDate"};
        for (String field : commonFields) {
            String value = firstFieldText(fields, field);
            if (value != null) {
                String outputName = "name".equals(field) ? "holderName" : field;
                if (("NuvamaNormalClosure".equals(template) || "NuvamaClosureTransfer".equals(template))
                        && "eSignDate".equals(field)) {
                    outputName = "esignDate";
                }
                addField(outputFields, "common", outputName, null, value);
                consumed.add(field);
            }
        }
        if (template.startsWith("Nuvama")) {
            String esignName = firstFieldText(fields, "esignName");
            if (StringUtils.isBlank(esignName)
                    && ("true".equalsIgnoreCase(firstFieldText(fields, "eSignPresent"))
                    || StringUtils.isNotBlank(firstFieldText(fields, "eSignDate")))) {
                // Some Nuvama PDFs carry the signer name only in the visible signature block,
                // not in the PDF signature dictionary. The signed holder is the printed name there.
                esignName = firstFieldText(fields, "name");
            }
            if (StringUtils.isNotBlank(esignName)) {
                addField(outputFields, "common", "esignName", null, esignName);
                consumed.add("esignName");
            }
        }
        if (template.startsWith("Bajaj")
                && !"true".equalsIgnoreCase(firstFieldText(fields, "eSignPresent"))) {
            consumed.add("eSignName");
        }
        addAddressFields(outputFields, fields, "correspondenceAddress", "correspondence", consumed);
        addAddressFields(outputFields, fields, "permanentAddress", "permanent", consumed);
        addProofFields(outputFields, fields, consumed);

        boolean upstoxBankModification = template.startsWith("Upstox")
                && "Bank Details".equals(modificationType);
        if (upstoxBankModification) {
            consumed.add("existingMobileNumber");
            consumed.add("newMobileNumber");
        } else {
            addPairedField(outputFields, fields, consumed, "contact", "mobileNumber",
                    "existingMobileNumber", "newMobileNumber");
        }
        if (template.startsWith("Bajaj")
                && FilenameUtils.getBaseName(fileName).equalsIgnoreCase("ONL140")) {
            consumed.add("existingEmailID");
            consumed.add("newEmailID");
        } else {
            addPairedField(outputFields, fields, consumed, "contact", "emailID",
                    "existingEmailID", "newEmailID");
        }
        addPairedField(outputFields, fields, consumed, "bank", "name",
                "bankExistingName", "bankNewName");
        addPairedField(outputFields, fields, consumed, "bank", "address",
                "bankExistingAddress", "bankNewAddress");
        addPairedField(outputFields, fields, consumed, "bank", "accountNumber",
                "bankExistingAccountNumber", "bankNewAccountNumber");
        addPairedField(outputFields, fields, consumed, "bank", "ifsc",
                "bankExistingIfsc", "bankNewIfsc");

        for (JsonNode field : fields) {
            String name = field.path("fieldRole").asText(field.path("fieldName").asText(""));
            String value = field.path("value").asText("");
            if (name.isBlank() || value.isBlank() || consumed.contains(name) || "photo".equals(name)) continue;
            if ("UpstoxModification".equals(template)
                    && !Set.of("eSignPresent", "boId", "uccCode", "dpId", "clientId", "pan", "name",
                    "eSignDate", "esignName", "esignDate", "modificationDate").contains(name)) continue;
            String group = "common";
            String attribute = name;
            if (name.startsWith("bank")) {
                group = "bank";
                attribute = name.substring(4);
                attribute = Character.toLowerCase(attribute.charAt(0)) + attribute.substring(1);
            } else if (name.startsWith("existing") || name.startsWith("new")) {
                String prefix = name.startsWith("existing") ? "existing" : "new";
                group = "contact";
                attribute = name.substring(prefix.length());
                attribute = Character.toLowerCase(attribute.charAt(0)) + attribute.substring(1);
            }
            addField(outputFields, group, attribute, null, value);
            consumed.add(name);
        }
        return output;
    }

    private static void addPairedField(com.fasterxml.jackson.databind.node.ArrayNode output, JsonNode fields,
                                       Set<String> consumed, String group, String name,
                                       String oldFieldName, String newFieldName) {
        String oldValue = firstFieldText(fields, oldFieldName);
        String newValue = firstFieldText(fields, newFieldName);
        consumed.add(oldFieldName);
        consumed.add(newFieldName);
        if (oldValue != null || newValue != null) {
            addField(output, group, name, oldValue, newValue);
        }
    }

    private static String inferModificationType(String fileName, JsonNode parsed, String sourceFolder) {
        String file = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        String template = parsed.path("templateName").asText("");
        if ("FyersAccountClosureForm".equals(template)) return "Account Closure Form";
        if ("NuvamaDDPI".equals(template)) return "DDPI";
        if ("NuvamaNomination".equals(template)) return "Nomination";
        if ("BajajNomination".equals(template) || "UpstoxNomination".equals(template)) return "Nomination";
        if (template.startsWith("Bajaj")) {
            if (file.matches(".*_a(?:\\.|$).*")) return "Correspondence & Permanent Address";
            if (file.matches(".*_b(?:\\.|$).*")) return "Bank Details";
            if (file.matches(".*_m(?:\\.|$).*")) return "Mobile Number";
            if (file.matches(".*_e(?:\\.|$).*")) return "Email ID";
            if (file.matches(".*_n(?:\\.|$).*")) return "Nomination";
            return "Account Modification";
        }
        if (template.startsWith("Upstox")) {
            if ("UpstoxModification".equals(template)) {
                String contentType = inferUpstoxContentType(parsed.path("fieldResults"));
                if (contentType != null) return contentType;
            }
            String folder = sourceFolder == null ? "" : sourceFolder.toLowerCase(Locale.ROOT);
            if (folder.contains("address")) return "Correspondence & Permanent Address";
            if (folder.contains("bank")) return "Bank Details";
            if (folder.contains("mobile")) return "Mobile Number";
            if (folder.contains("email")) return "Email ID";
            if (file.matches(".*_a(?:\\.|$).*")) return "Correspondence & Permanent Address";
            if (file.matches(".*_b(?:\\.|$).*")) return "Bank Details";
            if (file.matches(".*_m(?:\\.|$).*")) return "Mobile Number";
            if (file.matches(".*_e(?:\\.|$).*")) return "Email ID";
            return "Account Modification";
        }
        if (file.contains("address")) return "Correspondence & Permanent Address";
        if (file.contains("bank")) return "Bank Details";
        if (file.contains("mobile") || file.contains("email")) return "Mobile & Email";
        if (file.contains("nomination")) return "Nomination";
        return parsed.path("templateName").asText("Account modification");
    }

    private static void addProofFields(com.fasterxml.jackson.databind.node.ArrayNode output, JsonNode fields,
                                       Set<String> consumed) {
        String[][] mappings = {{"addressAsPerProofAddressLine1", "addressLine1"},
                {"addressAsPerProofAddressLine2", "addressLine2"},
                {"addressAsPerProofAddressLine3", "addressLine3"},
                {"proofCityDistrict", "cityOrDistrict"}, {"proofPinCode", "pincode"}, {"proofState", "state"}};
        for (String[] mapping : mappings) {
            String value = firstFieldText(fields, mapping[0]);
            if (value != null) addField(output, "addressAsPerProof", mapping[1], null, value);
            consumed.add(mapping[0]);
        }
    }

    private static void addAddressFields(com.fasterxml.jackson.databind.node.ArrayNode output, JsonNode fields,
                                         String group, String prefix, Set<String> consumed) {
        String existingPrefix = prefix + "Existing";
        String newPrefix = prefix + "New";
        for (int line = 1; line <= 3; line++) {
            String existing = firstFieldText(fields, existingPrefix + "AddressLine" + line);
            String newValue = firstFieldText(fields, newPrefix + "AddressLine" + line);
            consumed.add(existingPrefix + "AddressLine" + line);
            consumed.add(newPrefix + "AddressLine" + line);
            if (existing != null) existing = removeLocationSuffix(existing);
            if (newValue != null) newValue = removeLocationSuffix(newValue);
            addFieldIfEitherPresent(output, group, "addressLine" + line, existing, newValue);
        }
        for (String attribute : new String[]{"City", "State", "Country", "PinCode"}) {
            String existing = firstFieldText(fields, existingPrefix + attribute);
            String newValue = firstFieldText(fields, newPrefix + attribute);
            consumed.add(existingPrefix + attribute);
            consumed.add(newPrefix + attribute);
            String name = "PinCode".equals(attribute) ? "pinCode" : Character.toLowerCase(attribute.charAt(0)) + attribute.substring(1);
            addFieldIfEitherPresent(output, group, name, existing, newValue);
        }
    }

    private static void addFieldIfEitherPresent(com.fasterxml.jackson.databind.node.ArrayNode fields, String group,
                                                String name, String oldValue, String newValue) {
        if (StringUtils.isNotBlank(oldValue) || StringUtils.isNotBlank(newValue)) {
            addField(fields, group, name, oldValue, newValue);
        }
    }

    private static void addField(com.fasterxml.jackson.databind.node.ArrayNode fields, String group, String name,
                                 String oldValue, String newValue) {
        com.fasterxml.jackson.databind.node.ObjectNode field = fields.addObject();
        field.put("group", group);
        field.put("name", name);
        if (oldValue == null) field.putNull("oldValue"); else field.put("oldValue", oldValue);
        if (newValue == null) field.putNull("newValue"); else field.put("newValue", newValue);
        field.put("isModified", oldValue != null && newValue != null && !oldValue.equals(newValue));
    }

    private static void addFieldIfPresent(com.fasterxml.jackson.databind.node.ArrayNode fields, String group,
                                          String name, String value) {
        if (value != null && !value.isBlank()) {
            addField(fields, group, name, null, value);
        }
    }

    private static String normalizeNominationDate(String value) {
        if (value == null) return null;
        String normalized = value.replaceAll("(\\d)D(\\d)D(\\d)M(\\d)M(\\d)Y(\\d)Y(\\d)Y(\\d)Y",
                "$5$6$7$8$3$4$1$2");
        if (!normalized.equals(value)) return normalized;
        if (value.matches("\\d{2}[-/]\\d{2}[-/]\\d{4}")) {
            return value.replaceFirst("(\\d{2})[-/](\\d{2})[-/](\\d{4})", "$3$2$1");
        }
        if (value.matches("\\d{8}")) {
            return value.substring(4) + value.substring(2, 4) + value.substring(0, 2);
        }
        return value;
    }

    private static String normalizeNomineeDateOfBirth(String value) {
        if (value == null) return null;
        try {
            LocalDate date = LocalDate.parse(value.trim(),
                    DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.ENGLISH));
            return date.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        } catch (DateTimeParseException exception) {
            return value.trim();
        }
    }

    private static String combineHolderNames(JsonNode fields) {
        List<String> names = new ArrayList<>();
        for (String fieldName : new String[]{"holder1Name", "holder2Name", "holder3Name"}) {
            String name = firstFieldText(fields, fieldName);
            if (StringUtils.isNotBlank(name)) names.add(name);
        }
        return names.isEmpty() ? null : String.join(", ", names);
    }

    private static String normalizeClosureDate(String value) {
        if (value == null || value.isBlank()) return value;
        String trimmed = value.trim();
        DateTimeFormatter[] formats = {
                DateTimeFormatter.ofPattern("d-MMMM-uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d-MM-uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("d/MM/uuuu", Locale.ENGLISH),
                DateTimeFormatter.ofPattern("uuuuMMdd", Locale.ENGLISH),
                DateTimeFormatter.ISO_LOCAL_DATE
        };
        for (DateTimeFormatter format : formats) {
            try {
                return LocalDate.parse(trimmed, format).format(DateTimeFormatter.BASIC_ISO_DATE);
            } catch (DateTimeParseException ignored) {
                // Try the next supported closure or e-sign date format.
            }
        }
        return trimmed;
    }

    private static String normalizeNuvamaDdpiSigner(String value, String holderName) {
        if (StringUtils.isBlank(value)) return holderName;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?is)Digitally\\s+Signed\\s+by:\\s*(.*?)\\s+\\.\\s*\\d+\\s+S\\s+T")
                .matcher(value);
        return matcher.find() ? matcher.group(1).replaceAll("\\s+", " ").trim()
                : StringUtils.isBlank(holderName) ? value.trim() : holderName;
    }

    private static String isClosureESignValid(JsonNode fields) {
        String signed = firstFieldText(fields, "eSignPresent");
        String eSignDate = normalizeClosureDate(firstFieldText(fields, "eSignDate"));
        String closureDate = normalizeClosureDate(firstFieldText(fields, "closureDate"));
        Long workingDayDifference = closureDateWorkingDayDifference(eSignDate, closureDate);
        boolean valid = "true".equalsIgnoreCase(signed)
                && workingDayDifference != null && workingDayDifference <= 2;
        return Boolean.toString(valid);
    }

    private static Long closureDateWorkingDayDifference(String firstDate, String secondDate) {
        if (StringUtils.isBlank(firstDate) || StringUtils.isBlank(secondDate)) return null;
        try {
            LocalDate first = LocalDate.parse(firstDate, DateTimeFormatter.BASIC_ISO_DATE);
            LocalDate second = LocalDate.parse(secondDate, DateTimeFormatter.BASIC_ISO_DATE);
            LocalDate start = first.isBefore(second) ? first : second;
            LocalDate end = first.isBefore(second) ? second : first;
            long workingDays = 0;
            for (LocalDate day = start.plusDays(1); !day.isAfter(end); day = day.plusDays(1)) {
                if (day.getDayOfWeek() != java.time.DayOfWeek.SATURDAY
                        && day.getDayOfWeek() != java.time.DayOfWeek.SUNDAY) workingDays++;
            }
            return workingDays;
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static String normalizeNuvamaDpId(String value) {
        if (value == null || value.isBlank()) return value;
        String trimmed = value.trim();
        return trimmed.regionMatches(true, 0, "IN", 0, 2) ? trimmed : "IN" + trimmed;
    }

    private static String firstFieldText(JsonNode fields, String fieldName) {
        JsonNode value = firstField(fields, fieldName);
        return value == null || value.asText().isBlank() ? null : value.asText().trim();
    }

    private static String removeLocationSuffix(String address) {
        String cleaned = address.replaceAll("(?i)\\s*(pin\\s*code\\s*:|city\\s*:|state\\s*:|country\\s*:).*", "");
        return cleaned.replaceAll("\\s+", " ").trim();
    }

    private static JsonNode firstField(JsonNode fields, String fieldName) {
        for (JsonNode field : fields) {
            if (fieldName.equals(field.path("fieldRole").asText(field.path("fieldName").asText()))) {
                return field.path("value");
            }
        }
        return null;
    }
}
