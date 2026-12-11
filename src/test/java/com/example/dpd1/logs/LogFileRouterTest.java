package com.example.dpd1.logs;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LogFileRouterTest {
    @TempDir Path dir;
    @Test void routesByHeaderNotFilename() throws Exception {
        Path f = dir.resolve("arbitrary.csv");
        Files.writeString(f, "\uFEFFclient_id,DpCode,created_at,old_income,new_income\r\n");
        assertEquals(LogFileRouter.Client.FYERS, LogFileRouter.detect(f, StandardCharsets.UTF_8));
        Files.writeString(f, "\"action\",\"data\",\"requestid\",\"ucc\"\r\n");
        assertEquals(LogFileRouter.Client.UPSTOX, LogFileRouter.detect(f, StandardCharsets.UTF_8));
        Files.writeString(f, "data,requestid,ucc,client_id,DpCode,created_at\n");
        assertEquals(LogFileRouter.Client.UNKNOWN, LogFileRouter.detect(f, StandardCharsets.UTF_8));
        Files.writeString(f, "data,requestid,ucc,data\n");
        assertEquals(LogFileRouter.Client.UNKNOWN, LogFileRouter.detect(f, StandardCharsets.UTF_8));
    }
    @Test void archiveIsFlatAndReplacesChangedLogContent() throws Exception {
        Path archive = dir.resolve("processed");
        Path input = dir.resolve("file.csv");
        Path target = archive.resolve("file-processed.csv");
        Files.writeString(input, "original");
        LogArchive.move(input, archive);
        assertFalse(Files.exists(input));
        assertEquals("original", Files.readString(target));

        Files.writeString(input, "different");
        assertDoesNotThrow(() -> LogArchive.checkConflict(input, archive));
        LogArchive.move(input, archive);
        assertFalse(Files.exists(input));
        assertEquals("different", Files.readString(target));

        Files.writeString(input, "different");
        LogArchive.move(input, archive);
        assertFalse(Files.exists(input));
        assertEquals("different", Files.readString(target));
        try (var files = Files.list(archive)) {
            assertEquals(1L, files.count());
        }
    }

    @Test void versionedArchivePreservesDistinctContent() throws Exception {
        Path archive = dir.resolve("processed");
        Path input = dir.resolve("file.pdf");
        Files.writeString(input, "original");
        Path first = LogArchive.movePreservingVersions(input, archive);
        assertEquals(archive.resolve("file-processed.pdf"), first);
        assertFalse(Files.exists(input));

        Files.writeString(input, "different");
        Path second = LogArchive.movePreservingVersions(input, archive);
        assertEquals(archive.resolve("file-processed-v2.pdf"), second);
        assertEquals("original", Files.readString(first));
        assertEquals("different", Files.readString(second));
        assertFalse(Files.exists(input));

        Files.writeString(input, "different");
        assertEquals(second, LogArchive.movePreservingVersions(input, archive));
        assertFalse(Files.exists(input));
        try (var files = Files.list(archive)) {
            assertEquals(2L, files.count());
        }
    }

    @Test void archiveRejectsNonRegularTarget() throws Exception {
        Path archive = Files.createDirectory(dir.resolve("processed"));
        Path input = Files.writeString(dir.resolve("file.csv"), "original");
        Path target = Files.createDirectory(archive.resolve("file-processed.csv"));
        assertThrows(java.io.IOException.class, () -> LogArchive.checkConflict(input, archive));
        assertThrows(java.io.IOException.class, () -> LogArchive.move(input, archive));
        assertEquals("original", Files.readString(input));
        assertTrue(Files.isDirectory(target));
    }
}
