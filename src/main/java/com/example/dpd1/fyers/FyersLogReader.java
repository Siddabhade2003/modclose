package com.example.dpd1.fyers;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Parses Fyers audit CSV records without buffering the entire file. */
public final class FyersLogReader {
    private static final DateTimeFormatter AUDIT_TIME = new DateTimeFormatterBuilder()
        .appendPattern("uuuu-MM-dd HH:mm:ss")
        .optionalStart().appendFraction(ChronoField.NANO_OF_SECOND, 0, 6, true).optionalEnd()
        .appendPattern(" xx")
        .toFormatter(Locale.ROOT);

    public record AuditRecord(long rowNumber, String clientId, String boid,
        String pan, String section, String changeType, String fieldName,
        Timestamp createdAt, Timestamp completedAt, String oldValue, String newValue) { }

    public long read(Path csv, Charset charset, Consumer<AuditRecord> sink) throws IOException {
        try (CsvReader reader = new CsvReader(Files.newBufferedReader(csv, charset))) {
            Map<String, Integer> headers = headerIndex(reader.next());
            AuditLayout layout = auditLayout(headers);
            long rowNumber = 1;
            long imported = 0;
            List<String> record;
            while ((record = reader.next()) != null) {
                rowNumber++;
                if (record.size() == 1 && record.get(0).isBlank()) continue;
                String boid = value(record, headers, "dpcode").trim();
                if (!boid.matches("(?:[0-9]{8}|[0-9]{16})")) {
                    throw new IOException("Invalid DpCode at CSV row " + rowNumber);
                }
                String oldValue = layout.oldColumn == null ? null : value(record, headers, layout.oldColumn);
                String newValue = layout.newColumn == null ? null : value(record, headers, layout.newColumn);
                Timestamp createdAt = optionalTime(record, headers, "created_at");
                Timestamp completedAt = optionalTime(record, headers, layout.completedAtColumn);
                sink.accept(new AuditRecord(rowNumber, value(record, headers, "client_id"), boid,
                    optionalValue(record, headers, "pan"), optionalValue(record, headers, "section"),
                    layout.changeType, layout.fieldName, createdAt, completedAt, oldValue, newValue));
                imported++;
            }
            return imported;
        }
    }

    private static Map<String, Integer> headerIndex(List<String> header) throws IOException {
        if (header == null) throw new IOException("Audit CSV is empty");
        Map<String, Integer> columns = new HashMap<>();
        for (int index = 0; index < header.size(); index++) {
            String name = header.get(index).replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
            columns.put(name, index);
        }
        return columns;
    }

    private static AuditLayout auditLayout(Map<String, Integer> headers) throws IOException {
        for (String name : List.of("client_id", "dpcode", "created_at")) {
            if (!headers.containsKey(name)) throw new IOException("Missing audit CSV column: " + name);
        }
        if (has(headers, "old_address_corresponding", "new_address_corresponding", "completed_at"))
            return new AuditLayout("ADDRESS_MOD", "corresponding_address", "old_address_corresponding", "new_address_corresponding", "completed_at");
        if (has(headers, "old_email", "new_email", "completed_at"))
            return new AuditLayout("EMAIL_MOD", "email", "old_email", "new_email", "completed_at");
        if (has(headers, "old_mobile", "new_mobile", "completed_at"))
            return new AuditLayout("MOBILE_MOD", "mobile", "old_mobile", "new_mobile", "completed_at");
        if (has(headers, "old_income", "new_income", "completed_at"))
            return new AuditLayout("INCOME_MOD", "income", "old_income", "new_income", "completed_at");
        if (has(headers, "old_occupation", "new_occupation", "completed_at"))
            return new AuditLayout("OCCUPATION_MOD", "occupation", "old_occupation", "new_occupation", "completed_at");
        if (headers.containsKey("ddpiactivationtime"))
            return new AuditLayout("DDPI_REQUEST", "ddpi_activation_time", null, "ddpiactivationtime", "ddpiactivationtime");
        throw new IOException("Unsupported audit CSV layout. Expected address, email, mobile, income, occupation, or DDPI columns");
    }

    private static boolean has(Map<String, Integer> headers, String... names) {
        for (String name : names) if (!headers.containsKey(name)) return false;
        return true;
    }

    private static String value(List<String> record, Map<String, Integer> headers, String name) throws IOException {
        int index = headers.get(name);
        if (index >= record.size()) throw new IOException("Missing value for " + name);
        return record.get(index);
    }

    private static String optionalValue(List<String> record, Map<String, Integer> headers, String name) throws IOException {
        return headers.containsKey(name) ? value(record, headers, name) : null;
    }

    private static Timestamp optionalTime(List<String> record, Map<String, Integer> headers, String name) throws IOException {
        return name == null || !headers.containsKey(name) ? null : parseTime(value(record, headers, name));
    }

    private record AuditLayout(String changeType, String fieldName, String oldColumn, String newColumn,
                               String completedAtColumn) { }

    private static Timestamp parseTime(String raw) throws IOException {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        // DDPI exports use <nil> when an activation timestamp is not available.
        if (trimmed.equalsIgnoreCase("<nil>") || trimmed.equalsIgnoreCase("null") || trimmed.equalsIgnoreCase("n/a")) return null;
        String normalized = trimmed.replaceFirst("\\s+[+-]\\d{4}\\s+[+-]\\d{4}$", " +0000");
        try {
            LocalDateTime utc = OffsetDateTime.parse(normalized, AUDIT_TIME)
                .withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
            return Timestamp.valueOf(utc);
        } catch (RuntimeException error) {
            throw new IOException("Invalid audit timestamp: " + raw, error);
        }
    }

    /** Streaming RFC-4180-style reader supporting quoted commas, quotes, and line breaks. */
    static final class CsvReader implements AutoCloseable {
        private final Reader input;
        CsvReader(Reader input) { this.input = new BufferedReader(input); }
        List<String> next() throws IOException {
            List<String> values = new ArrayList<>();
            StringBuilder value = new StringBuilder();
            boolean quoted = false;
            boolean seen = false;
            for (;;) {
                int next = input.read();
                if (next == -1) {
                    if (!seen && value.isEmpty() && values.isEmpty()) return null;
                    if (quoted) throw new IOException("Unclosed quoted CSV value");
                    values.add(value.toString());
                    return values;
                }
                seen = true;
                char ch = (char) next;
                if (quoted) {
                    if (ch == '"') {
                        input.mark(1);
                        int following = input.read();
                        if (following == '"') value.append('"');
                        else { quoted = false; if (following != -1) input.reset(); }
                    } else value.append(ch);
                } else if (ch == '"' && value.isEmpty()) quoted = true;
                else if (ch == ',') { values.add(value.toString()); value.setLength(0); }
                else if (ch == '\n') { values.add(stripCr(value)); return values; }
                else value.append(ch);
            }
        }
        private static String stripCr(StringBuilder value) {
            int length = value.length();
            return length > 0 && value.charAt(length - 1) == '\r'
                ? value.substring(0, length - 1) : value.toString();
        }
        @Override public void close() throws IOException { input.close(); }
    }
}
