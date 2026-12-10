package com.example.dpd1.upstox;

import com.example.dpd1.status.FileStatusStore;
import com.example.dpd1.logs.LogArchive;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.ArrayNode;

@Component
public final class UpstoxLogImporter {
    private static final Logger log = LoggerFactory.getLogger(UpstoxLogImporter.class);
    private final UpstoxLogStore store;
    private final Path root;

    public UpstoxLogImporter(UpstoxLogStore store,
            @Value("${logs.root:C:/log}") String root) {
        this.store = store;
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    public synchronized void importFile(Path file, FileStatusStore.Attempt attempt) throws Exception {
        log.info("UPSTOX processing file: {}",file.getFileName());
        LogArchive.checkConflict(file, root.resolve("processed"));
        // Producers must publish by atomic rename and never edit published files.
        Path snapshot = Files.createTempFile(root, ".upstox-", ".tmp");
        try {
            Files.copy(file, snapshot, StandardCopyOption.REPLACE_EXISTING);
            String id = hash(snapshot);
            ArrayNode records = new UpstoxLogReader().read(snapshot);
            if (!id.equals(hash(file))) throw new IllegalStateException("Input changed");
            boolean inserted = store.save(id, file.getFileName().toString(), records, attempt);
            if (!id.equals(hash(file))) throw new IllegalStateException("Input changed after commit");
            LogArchive.move(file, root.resolve("processed"));
            attempt.completed((long) records.size());
            log.info("Upstox import completed; records={}, newFile={}", records.size(), inserted);
        } finally { Files.deleteIfExists(snapshot); }
    }

    private static String hash(Path path) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new DigestInputStream(Files.newInputStream(path), md)) {
            in.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(md.digest());
    }
}
