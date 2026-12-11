package com.example.dpd1.local;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LocalParseRunnerTest {
    @TempDir Path temp;
    private static final ObjectMapper JSON = new ObjectMapper();
    private record Result(int code, String output, String summary) { }

    private Result run(String... args) {
        var output = new ByteArrayOutputStream();
        var summary = new ByteArrayOutputStream();
        try (var out = new PrintStream(output, true, StandardCharsets.UTF_8);
             var err = new PrintStream(summary, true, StandardCharsets.UTF_8)) {
            int code = LocalParseRunner.run(args, out, err);
            return new Result(code, output.toString(StandardCharsets.UTF_8), summary.toString(StandardCharsets.UTF_8));
        }
    }

    @Test void dpd1PrintsActualReaderValuesAndPreservesInput() throws Exception {
        Path input = temp.resolve("08DPD1UX.01092026");
        String text = "BOID 1200000000000001\n1~0001~C1~Email~~new@example.invalid\n"
                + "BOID 1200000000000002\n1~0001~C2~Mobile~old~new\n";
        Files.writeString(input, text);
        Result result = run("dpd1", input.toString(), "--limit", "1");
        assertEquals(0, result.code());
        assertEquals(1, result.output().lines().count());
        var row = JSON.readTree(result.output());
        assertEquals("1200000000000001", row.path("boid").asText());
        assertEquals("", row.path("changes").get(0).path("old_value").asText());
        assertEquals("new@example.invalid", row.path("changes").get(0).path("new_value").asText());
        assertTrue(result.summary().contains("parsed=2 | rejected=0 | displayed=1"));
        assertEquals(text, Files.readString(input));
        try (var files = Files.list(temp)) { assertEquals(1, files.count()); }
    }

    @Test void rejectsMalformedDpd1BlockAndKeepsParsing() throws Exception {
        Path input = temp.resolve("08DPD1UX.01092026");
        Files.writeString(input, "BOID 1200000000000001\nbad~line\nBOID 1200000000000002\n1~0001~C1~Email~a~b\n");
        Result result = run("dpd1", input.toString(), "--all");
        assertEquals(1, result.code());
        assertEquals("REJECTED", JSON.readTree(result.output().lines().findFirst().orElseThrow()).path("status").asText());
        assertTrue(result.summary().contains("parsed=1 | rejected=1"));
    }

    @Test void routesBothLogFormatsAndPreservesParsedUpstoxJson() throws Exception {
        Path input = Path.of("local-test-samples", "logs");
        Result result = run("logs", input.toString(), "--all");
        assertEquals(0, result.code());
        var records = result.output().lines().map(JSON::readTree).toList();
        var fyers = records.stream().filter(r -> "fyers".equals(r.path("source").asText())).findFirst().orElseThrow();
        var upstox = records.stream().filter(r -> "upstox".equals(r.path("source").asText())).findFirst().orElseThrow();
        assertEquals("old@example.invalid", fyers.path("old_value").asText());
        assertEquals("2026-09-05 04:30:00", fyers.path("log_created_at").asText());
        assertEquals("TEST01", upstox.path("ucc").asText());
        assertEquals("new@example.invalid", upstox.path("log").path("newEmail").asText());
        assertFalse(upstox.has("log_old_value"));
        assertEquals(1, run("fyers", input.resolve("upstox.csv").toString()).code());
    }

    @Test void parsesNomineeAndDdpiWithoutStores() {
        Result nominee = run("nominee", "local-test-samples/nominee", "--all");
        assertEquals(0, nominee.code());
        var rows = nominee.output().lines().map(JSON::readTree).toList();
        assertEquals(2, rows.size());
        assertTrue(rows.get(0).path("nominee_registry").path("dob").isNull());
        assertEquals("2015-09-05", rows.get(1).path("nominee_registry").path("dob").asText());
        Result ddpi = run("ddpi", "local-test-samples/ddpi", "--all");
        assertEquals(0, ddpi.code());
        assertEquals("2026-09-05", JSON.readTree(ddpi.output()).path("ddpi_registry").path("registrationDate").asText());
    }

    @Test void countsOnlyAndBadArguments() {
        Result result = run("dpd1", "local-test-samples/dpd1", "--limit", "0");
        assertEquals(0, result.code()); assertTrue(result.output().isEmpty());
        assertTrue(result.summary().contains("parsed=2 | rejected=0 | displayed=0"));
        assertEquals(2, run("unknown", "x").code());
        assertEquals(2, run("logs", temp.resolve("missing").toString()).code());
        assertEquals(2, run("logs", temp.toString(), "--limit", "-1").code());
    }
    @Test void dpd1VariableWidthPreviewPreservesRawTokens() throws Exception {
        Path input=temp.resolve("08DPD1UX 5 OCT");
        Files.writeString(input,"BOID 1200000000000001\n1~0001~C1~Label~a~b~c\n");
        Result result=run("dpd1",input.toString(),"--all");
        assertEquals(0,result.code());
        var change=JSON.readTree(result.output()).path("changes").get(0);
        assertEquals("AMBIGUOUS_EXTRA_FIELDS",change.path("mapping_status").asText());
        assertTrue(change.path("old_value").isNull()); assertTrue(change.path("new_value").isNull());
        assertEquals("c",change.path("raw_fields").get(6).asText());
        assertTrue(result.summary().contains("parsed=1 | rejected=0"));
    }
}
