package com.example.dpd1.logs;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.*;
import java.util.*;

/** Classifies only known CSV signatures; never guesses from filenames. */
public final class LogFileRouter {
    public enum Client { FYERS, UPSTOX, UNKNOWN }
    private LogFileRouter() { }

    public static Client detect(Path file, Charset charset) throws IOException {
        try (PushbackReader reader = new PushbackReader(Files.newBufferedReader(file, charset), 1)) {
            int first = reader.read();
            if (first != -1 && first != 0xFEFF) reader.unread(first);
            List<String> header = LogCsvRow.row(reader);
            if (header == null) return Client.UNKNOWN;
            Set<String> normalized = new HashSet<>();
            for (String name : header) {
                if (!normalized.add(name.trim().toLowerCase(Locale.ROOT))) return Client.UNKNOWN;
            }
            boolean fyers = normalized.containsAll(List.of("client_id", "dpcode", "created_at"));
            // Upstox's existing parser requires the literal lowercase data column.
            boolean upstox = Collections.frequency(header, "data") == 1
                && header.containsAll(List.of("requestid", "ucc"));
            if (fyers == upstox) return Client.UNKNOWN;
            return fyers ? Client.FYERS : Client.UPSTOX;
        }
    }
}
