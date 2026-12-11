package com.example.dpd1.logs;

import java.io.*;
import java.util.*;

public final class LogCsvRow {
    private LogCsvRow() { }
    // CSV quoting: embedded commas, doubled quotes, CRLF and multiline fields.
    public static List<String> row(PushbackReader r) throws IOException {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false, closed = false, started = false;
        int ch;
        while ((ch = r.read()) != -1) {
            started = true;
            if (quoted) {
                if (ch == '"') {
                    int next = r.read();
                    if (next == '"') cell.append('"');
                    else { quoted = false; closed = true; if (next != -1) r.unread(next); }
                } else cell.append((char)ch);
            } else if (ch == ',' || ch == '\n' || ch == '\r') {
                cells.add(cell.toString()); cell.setLength(0); closed = false;
                if (ch != ',') {
                    if (ch == '\r') { int next = r.read(); if (next != -1 && next != '\n') r.unread(next); }
                    return cells;
                }
            } else if (closed) throw new IOException("Unexpected character after quoted CSV field");
            else if (ch == '"') {
                if (cell.length() != 0) throw new IOException("Unexpected quote in CSV field");
                quoted = true;
            } else cell.append((char)ch);
        }
        if (quoted) throw new IOException("Unclosed CSV quote");
        if (!started) return null;
        cells.add(cell.toString()); return cells;
    }
}
