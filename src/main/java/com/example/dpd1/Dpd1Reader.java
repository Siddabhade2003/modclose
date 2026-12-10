package com.example.dpd1;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;

/** Byte offsets refer to the original file, including CR/LF bytes. */
public final class Dpd1Reader implements AutoCloseable {
    public static final int MAX_LINE_BYTES = 1_048_576;
    public static final int MAX_RECORD_BYTES = 4_194_304;
    public static final class Change {
        public final long offset;
        public final String[] fields;
        Change(long offset, String[] fields) { this.offset = offset; this.fields = fields; }
    }
    public static final class Record {
        public long start, end;
        public String boid, error;
        public final List<Change> changes = new ArrayList<>();
        public final StringBuilder raw = new StringBuilder();
    }
    private static final class Line {
        final long start;
        final String text;
        Line(long start, String text) { this.start = start; this.text = text; }
    }
    private final Path path;
    private final Charset charset;
    private InputStream in;
    private long position;
    private Line pending;
    public Dpd1Reader(Path path, long offset, Charset charset) throws IOException {
        this.path = path; this.charset = charset; reopen(offset);
    }
    public void reopen(long offset) throws IOException {
        close();
        InputStream opened = Files.newInputStream(path);
        try { opened.skipNBytes(offset); }
        catch (IOException e) { opened.close(); throw e; }
        in = new BufferedInputStream(opened); position = offset; pending = null;
    }
    public long nextOffset() { return pending == null ? position : pending.start; }
    private Line line() throws IOException {
        long start = position;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            position++;
            if (b == '\n') break;
            if (bytes.size() >= MAX_LINE_BYTES) throw new IOException("Line exceeds byte limit at " + start);
            bytes.write(b);
        }
        if (b == -1 && bytes.size() == 0) return null;
        byte[] value = bytes.toByteArray();
        int length = value.length;
        if (length > 0 && value[length - 1] == '\r') length--;
        String text = charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(value, 0, length)).toString();
        if (start == 0 && text.startsWith("\uFEFF")) text = text.substring(1);
        return new Line(start, text);
    }
    public Record next() throws IOException {
        Line first = pending == null ? line() : pending;
        pending = null;
        if (first == null) return null;
        Record r = new Record(); r.start = first.start;
        r.raw.append(first.text).append('\n');
        if (first.text.matches("BOID [0-9]{16}")) r.boid = first.text.substring(5);
        else r.error = "Expected BOID followed by exactly 16 digits";
        Line current;
        while ((current = line()) != null) {
            if (current.text.startsWith("BOID ")) { pending = current; break; }
            if (position - r.start > MAX_RECORD_BYTES) throw new IOException("BOID block exceeds byte limit at " + r.start);
            r.raw.append(current.text).append('\n');
            String[] f = current.text.split("~", -1);
            if (f.length != 6) r.error = "Expected six tilde-separated fields at byte " + current.start;
            else if (f[0].length() > 64 || f[1].length() > 64 || f[2].length() > 64)
                r.error = "Invalid segment/sequence/field code at byte " + current.start;
            else r.changes.add(new Change(current.start, f));
        }
        r.end = nextOffset();
        if (r.changes.isEmpty() && r.error == null) r.error = "BOID block has no changes";
        return r;
    }
    @Override public void close() throws IOException { if (in != null) { in.close(); in = null; } }
}
