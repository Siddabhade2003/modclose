package com.example.dpd1.logs;

import com.example.dpd1.ProcessedFiles;
import java.io.IOException;
import java.nio.file.*;

/** Flat archive. Existing callers replace; DPD1 can retain distinct physical versions. */
public final class LogArchive {
    private LogArchive() { }
    private static Path target(Path input, Path processed) {
        return processed.resolve(ProcessedFiles.processedName(input.getFileName().toString()));
    }
    public static void checkConflict(Path input, Path processed) throws IOException {
        Path target=target(input,processed);
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS)
                && !Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Archive target is not a regular file");
        }
    }
    public static void move(Path input, Path processed) throws IOException {
        Files.createDirectories(processed);
        checkConflict(input,processed);
        Path target=target(input,processed);
        if(Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS) && Files.mismatch(input,target)==-1) {
            Files.delete(input);
        } else {
            // Keep the previous archive until this point. The directories share one root/filesystem.
            Files.move(input,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }
    }
    /**
     * Preserve all distinct DPD1 archive contents. The caller holds its per-file
     * import lock. Do not use REPLACE_EXISTING or ATOMIC_MOVE here: ATOMIC_MOVE
     * may overwrite a destination on some file systems.
     * Database identity always remains the original inbox filename.
     */
    public static Path movePreservingVersions(Path input, Path processed) throws IOException {
        Files.createDirectories(processed);
        String original = input.getFileName().toString();
        String base = ProcessedFiles.processedName(original);
        int dot = base.lastIndexOf('.');
        for (long version = 1; version < Long.MAX_VALUE; version++) {
            String name = version == 1 ? base : (dot <= 0
                    ? base + "-v" + version
                    : base.substring(0,dot) + "-v" + version + base.substring(dot));
            Path candidate = processed.resolve(name);
            if (Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)) {
                if (!Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Archive target is not a regular file: " + name);
                }
                if (Files.mismatch(input,candidate) == -1) {
                    Files.delete(input);
                    return candidate;
                }
                continue;
            }
            try {
                // No replacement option: an existing archive must not be overwritten.
                return Files.move(input,candidate);
            } catch (FileAlreadyExistsException collision) {
                // Another writer claimed this slot. Recheck it, including content.
                version--;
            }
        }
        throw new IOException("Archive version limit reached: " + original);
    }
}
