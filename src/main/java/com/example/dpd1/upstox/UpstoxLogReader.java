package com.example.dpd1.upstox;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import tools.jackson.databind.*;
import tools.jackson.databind.node.ArrayNode;

public final class UpstoxLogReader {
    private final ObjectMapper mapper = new ObjectMapper();
    public ArrayNode read(Path file) throws IOException {
        ArrayNode result = mapper.createArrayNode();
        try (PushbackReader reader = new PushbackReader(Files.newBufferedReader(file, StandardCharsets.UTF_8), 1)) {
            int first = reader.read();
            if (first != -1 && first != 0xFEFF) reader.unread(first);
            List<String> header = row(reader);
            if (header == null || Collections.frequency(header, "data") != 1)
                throw new IOException("Expected exactly one data column");
            int index = header.indexOf("data");
            List<String> fields;
            long number = 1;
            Set<String> ids = new HashSet<>();
            while ((fields = row(reader)) != null) {
                number++;
                if (fields.size() == 1 && fields.get(0).isBlank()) continue;
                if (fields.size() != header.size()) throw new IOException("Column count mismatch at CSV record " + number);
                JsonNode data;
                try { data = mapper.readTree(fields.get(index)); }
                catch (RuntimeException e) { throw new IOException("Invalid JSON at CSV record " + number); }
                if (data == null || !data.isObject()) throw new IOException("Expected JSON object at record " + number);
                // Bank logs carry request ID and UCC in the outer CSV columns.
                var object = (tools.jackson.databind.node.ObjectNode) data;
                for (String key : List.of("requestId", "ucc")) {
                    if (object.path(key).isMissingNode() || object.path(key).isNull()
                            || (object.path(key).isString() && object.path(key).asText().isBlank())) {
                        int column = header.indexOf(key.equals("requestId") ? "requestid" : "ucc");
                        if (column >= 0 && !fields.get(column).isBlank()) {
                            object.put(key, fields.get(column));
                        }
                    }
                }
                for (String key : List.of("requestId", "boid", "ucc")) {
                    if (!data.path(key).isString() || data.path(key).asText().isBlank())
                        throw new IOException("Missing " + key + " at record " + number);
                }
                if (!ids.add(data.path("requestId").asText())) throw new IOException("Duplicate requestId at record " + number);
                result.add(data);
            }
        }
        return result;
    }
    static List<String> row(PushbackReader reader) throws IOException {
        return com.example.dpd1.logs.LogCsvRow.row(reader);
    }
}
