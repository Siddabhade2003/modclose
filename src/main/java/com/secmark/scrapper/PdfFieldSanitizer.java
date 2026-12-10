package com.secmark.scrapper;

import com.secmark.scrapper.api.parser.ITextParser;
import com.secmark.scrapper.api.vo.FieldResult;
import com.secmark.scrapper.api.vo.PdfScrapperResult;
import org.apache.commons.lang3.StringUtils;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Cleans raw PDF fields before JSON conversion; rules copied from the supplied trigger. */
final class PdfFieldSanitizer {
    private PdfFieldSanitizer() { }

    static void sanitize(PdfScrapperResult result, byte[] pdfBytes) throws Exception {
        List<FieldResult> santizedResults=new ArrayList<>();
        if (result.getFieldResults() != null) {
            Map<String, String> originalFieldValues = new HashMap<>();
            result.getFieldResults().forEach(fr -> {
                if (fr != null && fr.getFieldRole() != null && fr.getValue() != null) {
                    originalFieldValues.putIfAbsent(fr.getFieldRole(), fr.getValue());
                }
            });
            if ("NuvamaModificationAddress".equals(result.getTemplateName())
                    && (StringUtils.isNotBlank(originalFieldValues.get("bankExistingName"))
                    || StringUtils.isNotBlank(originalFieldValues.get("bankNewName")))) {
                List<String> ifscCodes = new ITextParser().extractIfscCodes(pdfBytes, 1);
                if (!ifscCodes.isEmpty()) {
                    setFieldValueIfMissing(result.getFieldResults(), "bankExistingIfsc", ifscCodes.get(0));
                }
                if (ifscCodes.size() > 1) {
                    setFieldValueIfMissing(result.getFieldResults(), "bankNewIfsc", ifscCodes.get(1));
                }
            }
            if ("NuvamaModificationAddress".equals(result.getTemplateName())) {
                String proofCity = originalFieldValues.get("proofCityDistrict");
                setFieldValueIfPresent(result.getFieldResults(), "correspondenceExistingCity",
                        matchProofCity(extractTrailingUppercaseCity(originalFieldValues.get("correspondenceExistingAddress")), proofCity));
                setFieldValueIfPresent(result.getFieldResults(), "correspondenceNewCity",
                        matchProofCity(extractNewAddressCity(originalFieldValues.get("correspondenceNewAddress")), proofCity));
                setFieldValueIfPresent(result.getFieldResults(), "permanentExistingCity",
                        matchProofCity(extractTrailingUppercaseCity(originalFieldValues.get("permanentExistingAddress")), proofCity));
                setFieldValueIfPresent(result.getFieldResults(), "permanentNewCity",
                        matchProofCity(extractNewAddressCity(originalFieldValues.get("permanentNewAddress")), proofCity));
            }
            result.getFieldResults().forEach(fr -> {
                if (fr != null) {
                    String role = fr.getFieldRole();
                    if (role != null && role.toLowerCase(Locale.ROOT).contains("date")
                            && !StringUtils.isBlank(fr.getValue())) {
                        fr.setValue(formatDateYYYYMMDD(fr.getValue()));
                    }
                    if (isAddressField(role) && !StringUtils.isBlank(fr.getValue())) {
                        fr.setValue(removeAddressLocationSuffix(fr.getValue()));
                    }
                    if (!isCombinedModificationAddressField(role)
                            && !StringUtils.isBlank(fr.getValue()) && !fr.getValue().equalsIgnoreCase("null")
                            && !isPlaceholderOnly(fr.getValue())){
                        santizedResults.add(fr);
                        //logger.log("{} - {} -> {}", fr.getFieldName(), fr.getPageNumber(), fr.getValue());
                    }

                }
            });
            result.setFieldResults(santizedResults);
        }

    }

    private static String formatDateYYYYMMDD(String value) {
        String input = value.trim();
        DateTimeFormatter[] formats = {
                DateTimeFormatter.ISO_LOCAL_DATE,
                DateTimeFormatter.ofPattern("dd-MM-uuuu"),
                DateTimeFormatter.ofPattern("dd/MM/uuuu"),
                DateTimeFormatter.ofPattern("ddMMuuuu"),
                DateTimeFormatter.ofPattern("uuuuMMdd"),
                DateTimeFormatter.ofPattern("MM/dd/uuuu"),
                DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.ENGLISH),
                new DateTimeFormatterBuilder()
                        .parseCaseInsensitive()
                        .appendPattern("dd-MMM-uuuu")
                        .toFormatter(Locale.ENGLISH)
        };
        for (DateTimeFormatter format : formats) {
            try {
                return LocalDate.parse(input, format).format(DateTimeFormatter.BASIC_ISO_DATE);
            } catch (DateTimeParseException ignored) {
                // Try the next supported date format.
            }
        }
        return input;
    }

    private static boolean isAddressField(String fieldName) {
        return fieldName != null && fieldName.matches("(?i).*(address|addressline[123])$");
    }

    private static boolean isCombinedModificationAddressField(String fieldName) {
        return fieldName != null && fieldName.matches("(?i)^(correspondence|permanent)(existing|new)address$");
    }

    /** Keep the address text in its own field; location values are extracted by their own template rules. */
    private static String removeAddressLocationSuffix(String value) {
        return value.replaceAll("(?i)\\s*(?:pin\\s*code\\s*:|city\\s*:|state\\s*:|country\\s*:).*", "")
                .replaceAll("\\s+", " ").trim();
    }

    private static String extractAddressTextBeforePinCode(String address) {
        if (address == null) return null;
        int pinCodeIndex = address.toLowerCase(Locale.ROOT).indexOf("pin code");
        return (pinCodeIndex >= 0 ? address.substring(0, pinCodeIndex) : address).trim();
    }

    private static String extractTrailingUppercaseCity(String address) {
        String addressText = extractAddressTextBeforePinCode(address);
        if (addressText == null) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("([A-Z]{3,})\\s*$").matcher(addressText);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private static String extractNewAddressCity(String address) {
        String addressText = extractAddressTextBeforePinCode(address);
        if (addressText == null) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("-{2,}\\s*([A-Za-z][A-Za-z .'-]*?)\\s*$").matcher(addressText);
        if (matcher.find()) return matcher.group(1).trim();

        matcher = java.util.regex.Pattern.compile("([A-Z][a-z]+|[A-Z]{3,})\\s*$").matcher(addressText);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private static String matchProofCity(String extractedCity, String proofCity) {
        if (StringUtils.isBlank(extractedCity) || StringUtils.isBlank(proofCity)) return extractedCity;
        String candidate = extractedCity.replaceAll("\\s+", "");
        String reference = proofCity.trim();
        return candidate.toLowerCase(Locale.ROOT).endsWith(reference.replaceAll("\\s+", "").toLowerCase(Locale.ROOT))
                ? reference : extractedCity;
    }

    private static void setFieldValueIfPresent(List<FieldResult> results, String fieldName, String value) {
        if (StringUtils.isBlank(value)) return;
        for (FieldResult result : results) {
            if (fieldName.equals(result.getFieldRole()) && StringUtils.isBlank(result.getValue())) {
                result.setValue(value);
            }
        }
    }

    private static void setFieldValueIfMissing(List<FieldResult> results, String fieldName, String value) {
        if (StringUtils.isBlank(value)) return;
        for (FieldResult result : results) {
            if (fieldName.equals(result.getFieldRole())) {
                if (StringUtils.isBlank(result.getValue())) result.setValue(value);
                return;
            }
        }
        FieldResult field = new FieldResult();
        field.setPageNumber("1");
        field.setFieldName(fieldName);
        field.setFieldRole(fieldName);
        field.setValue(value);
        results.add(field);
    }

    private static boolean isPlaceholderOnly(String value) {
        if (value == null || value.isBlank()) return true;
        String[] tokens = value.toLowerCase().split("[^a-z]+");
        boolean hasLabel = false;
        for (String token : tokens) {
            if (token.isBlank()) continue;
            if (!Set.of("address", "pin", "code", "city", "state", "country").contains(token)) {
                return false;
            }
            hasLabel = true;
        }
        return hasLabel;
    }

}
