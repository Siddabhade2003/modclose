package com.example.dpd1.local;

import com.example.dpd1.Dpd1FileName;
import com.example.dpd1.Dpd1Reader;
import com.example.dpd1.ddpi.DdpiRegistryReader;
import com.example.dpd1.fyers.FyersLogReader;
import com.example.dpd1.logs.LogFileRouter;
import com.example.dpd1.nominee.NomineeRegistryReader;
import com.example.dpd1.upstox.UpstoxLogReader;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.Locale;

/** Read-only terminal preview of the production readers; never initializes Spring or a store. */
public final class LocalParseRunner {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int DEFAULT_LIMIT = 20;
    private LocalParseRunner() { }

    public static void main(String[] args) {
        int code = run(args, System.out, System.err);
        if (code != 0) System.exit(code);
    }

    /** args: source, file/directory, optional --limit N / --all and --charset NAME. */
    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            usage(out); return 0;
        }
        if (args.length < 2) { usage(err); return 2; }
        final String source;
        final Path input;
        int limit = DEFAULT_LIMIT;
        Charset charset = StandardCharsets.UTF_8;
        try {
            source = switch (args[0].toLowerCase(Locale.ROOT)) {
                case "dpd1", "upstox", "fyers", "nominee", "ddpi" -> args[0].toLowerCase(Locale.ROOT);
                case "log", "logs" -> "logs";
                case "nominee-registry", "nomineeregistry" -> "nominee";
                case "ddpi-registry", "ddpiregistry" -> "ddpi";
                default -> throw new IllegalArgumentException("Unknown source: " + args[0]);
            };
            input = Path.of(args[1]);
            for (int i = 2; i < args.length; i++) {
                switch (args[i]) {
                    case "--all" -> limit = Integer.MAX_VALUE;
                    case "--limit" -> {
                        if (++i >= args.length) throw new IllegalArgumentException("Missing --limit value");
                        limit = Integer.parseInt(args[i]);
                        if (limit < 0) throw new IllegalArgumentException("Limit must be nonnegative");
                    }
                    case "--charset" -> {
                        if (++i >= args.length) throw new IllegalArgumentException("Missing --charset value");
                        charset = Charset.forName(args[i]);
                    }
                    default -> throw new IllegalArgumentException("Unknown option: " + args[i]);
                }
            }
        } catch (RuntimeException e) {
            err.println("ERROR: " + e.getMessage()); usage(err); return 2;
        }
        try {
            List<Path> files;
            if (Files.isRegularFile(input, LinkOption.NOFOLLOW_LINKS)) {
                // An explicit file is tested even if its name is unusual, so the reader can report errors.
                files = List.of(input);
            } else if (Files.isDirectory(input, LinkOption.NOFOLLOW_LINKS)) {
                try (var stream = Files.list(input)) {
                    files = stream.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                            .filter(p -> eligible(source, p)).sorted().toList();
                }
            } else {
                err.println("ERROR: File or folder not found: " + input); return 2;
            }
            if (files.isEmpty()) { err.println("ERROR: No matching input files in " + input); return 2; }
            err.println("LOCAL PARSE ONLY - no database, scheduler, or archive operations.");
            if (List.of("logs", "upstox").contains(source)) {
                err.println("Upstox preview shows parsed log JSON; SQL-derived log_old_value/log_new_value are not executed offline.");
            }
            long accepted = 0, rejected = 0, shown = 0;
            int failedFiles = 0;
            for (Path file : files) {
                Preview preview = new Preview(file, limit, out);
                boolean failed = false;
                try { parse(source, file, charset, preview); }
                catch (Exception e) {
                    failed = true;
                    err.printf("ERROR [%s]: %s: %s%n", file.getFileName(), e.getClass().getSimpleName(), e.getMessage());
                }
                if (failed || preview.rejected > 0) failedFiles++;
                accepted += preview.accepted;
                rejected += preview.rejected;
                shown += preview.shown;
                err.printf("FILE %s | status=%s | parsed=%d | rejected=%d | displayed=%d%n",
                        file.getFileName(), failed ? "ERROR (possibly partial)" : preview.rejected > 0 ? "HAS_REJECTS" : "OK",
                        preview.accepted, preview.rejected, preview.shown);
                if (preview.variableWidthChanges > 0) {
                    err.printf("DPD1 variable-width changes=%d | inspect mapping_status and raw_fields%n", preview.variableWidthChanges);
                }
            }
            err.printf("SUMMARY | files=%d | files_with_errors=%d | parsed=%d | rejected=%d | displayed=%d%n",
                    files.size(), failedFiles, accepted, rejected, shown);
            return failedFiles == 0 && !out.checkError() ? 0 : 1;
        } catch (IOException | RuntimeException e) {
            err.println("ERROR: " + e.getMessage()); return 1;
        }
    }

    private static boolean eligible(String source, Path p) {
        String name = p.getFileName().toString();
        String lower = name.toLowerCase(Locale.ROOT);
        return switch (source) {
            case "dpd1" -> Dpd1FileName.isValid(name);
            case "nominee" -> !name.startsWith("~$") && lower.endsWith(".xlsx");
            case "ddpi" -> !name.startsWith("~$") && (lower.endsWith(".xlsx") || lower.endsWith(".xls"));
            default -> lower.endsWith(".csv");
        };
    }

    private static void parse(String source, Path file, Charset charset, Preview preview) throws Exception {
        switch (source) {
            case "dpd1" -> parseDpd1(file, charset, preview);
            case "logs", "upstox", "fyers" -> parseLog(source, file, charset, preview);
            case "nominee" -> {
                for (var r : new NomineeRegistryReader().read(file)) {
                    ObjectNode row = preview.row("nominee");
                    row.put("source_record_key", "row:" + r.rowNumber());
                    row.put("boid", r.boid());
                    ObjectNode data = row.putObject("nominee_registry");
                    data.put("boid", r.boid()); data.put("nomineeName", r.nomineeName());
                    text(data, "dob", r.dob()); data.put("relationship", r.relationship());
                    preview.accept(row);
                }
            }
            case "ddpi" -> {
                for (var r : new DdpiRegistryReader().read(file)) {
                    ObjectNode row = preview.row("ddpi");
                    row.put("source_record_key", "row:" + r.rowNumber()); row.put("boid", r.boid());
                    ObjectNode data = row.putObject("ddpi_registry");
                    data.put("boid", r.boid()); data.put("poaType", r.poaType());
                    data.put("boAccountName", r.boAccountName()); data.put("registrationDate", r.registrationDate());
                    preview.accept(row);
                }
            }
            default -> throw new IllegalArgumentException("Unknown source");
        }
    }

    private static void parseDpd1(Path file, Charset charset, Preview preview) throws IOException {
        String fileDate = Dpd1FileName.accountDate(file.getFileName().toString());
        try (var reader = new Dpd1Reader(file, 0, charset)) {
            Dpd1Reader.Record r;
            while ((r = reader.next()) != null) {
                ObjectNode row = preview.row("dpd1");
                row.put("file_date", fileDate); text(row, "boid", r.boid);
                row.put("start_offset", r.start); row.put("end_offset", r.end);
                if (r.error != null) {
                    row.put("reason", r.error); preview.reject(row); continue;
                }
                var changes = row.putArray("changes");
                for (var c : r.changes) {
                    ObjectNode change = changes.addObject();
                    String[] f = c.fields;
                    change.put("segment_code", f[0]); change.put("sequence_code", f[1]);
                    change.put("field_code", f[2]); text(change, "field_label", f[3]);
                    text(change, "old_value", f[4]); text(change, "new_value", f[5]);
                    if (c.mappingStatus != null) {
                        change.put("mapping_status", c.mappingStatus);
                        change.put("field_count", c.rawFields.length);
                        var raw = change.putArray("raw_fields");
                        for (String value : c.rawFields) raw.add(value);
                        preview.variableWidthChanges++;
                    }
                    change.put("line_offset", c.offset);
                }
                preview.accept(row);
            }
        }
    }

    private static void parseLog(String source, Path file, Charset charset, Preview preview) throws IOException {
        var client = LogFileRouter.detect(file, charset);
        if (client == LogFileRouter.Client.UNKNOWN) throw new IOException("Unknown or ambiguous client CSV layout");
        if (!source.equals("logs") && !source.equalsIgnoreCase(client.name())) {
            throw new IOException("CSV belongs to " + client + ", not " + source);
        }
        if (client == LogFileRouter.Client.UPSTOX) {
            for (JsonNode data : new UpstoxLogReader().read(file)) {
                ObjectNode row = preview.row("upstox");
                row.put("source_record_key", data.path("requestId").asText());
                row.put("boid", data.path("boid").asText()); row.put("ucc", data.path("ucc").asText());
                row.set("log", data);
                preview.accept(row);
            }
        } else {
            new FyersLogReader().read(file, charset, r -> {
                ObjectNode row = preview.row("fyers");
                row.put("record_number", r.rowNumber()); row.put("boid", r.boid());
                text(row, "client_id", r.clientId()); text(row, "pan", r.pan()); text(row, "section", r.section());
                text(row, "change_type", r.changeType()); text(row, "field_name", r.fieldName());
                text(row, "log_created_at", timestamp(r.createdAt())); text(row, "log_completed_at", timestamp(r.completedAt()));
                text(row, "old_value", r.oldValue()); text(row, "new_value", r.newValue());
                preview.accept(row);
            });
        }
    }

    private static String timestamp(Timestamp value) {
        return value == null ? null : value.toLocalDateTime().format(new DateTimeFormatterBuilder()
                .appendPattern("uuuu-MM-dd HH:mm:ss").appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true).toFormatter(Locale.ROOT));
    }

    private static void text(ObjectNode n, String key, String value) {
        if (value == null) n.putNull(key); else n.put(key, value);
    }

    private static final class Preview {
        private final Path file;
        private final int limit;
        private final PrintStream out;
        private long accepted, rejected, shown, variableWidthChanges;
        Preview(Path file, int limit, PrintStream out) { this.file = file; this.limit = limit; this.out = out; }
        ObjectNode row(String source) {
            ObjectNode n = JSON.createObjectNode();
            n.put("source", source); n.put("file_name", file.getFileName().toString()); return n;
        }
        void accept(ObjectNode row) { accepted++; row.put("status", "PARSED"); display(row); }
        void reject(ObjectNode row) { rejected++; row.put("status", "REJECTED"); display(row); }
        void display(ObjectNode row) {
            if (shown < limit) { out.println(JSON.writeValueAsString(row)); shown++; }
        }
    }

    private static void usage(PrintStream out) {
        out.println("Usage: java -jar target/modclose-1.0.0.jar --local-parse <source> <file-or-folder> [--limit N | --all] [--charset NAME]");
        out.println("Sources: dpd1, logs (auto-detect), upstox, fyers, nominee, ddpi");
        out.println("Default: display first 20 records per file; parse all records. --limit 0 = counts only.");
        out.println("UTF-8 default; --charset applies to DPD1, log routing and Fyers (Upstox reader always UTF-8).");
        out.println("JSON records on stdout; status and summary on stderr. Input files are never modified.");
    }
}
