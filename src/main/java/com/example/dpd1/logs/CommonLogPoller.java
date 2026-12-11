package com.example.dpd1.logs;

import com.example.dpd1.status.FileStatusStore;
import com.example.dpd1.fyers.FyersLogImporter;
import com.example.dpd1.upstox.UpstoxLogImporter;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.*;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** The only scheduler that scans client log files. */
@Component
public final class CommonLogPoller {
    private static final Logger log = LoggerFactory.getLogger(CommonLogPoller.class);
    private final FyersLogImporter fyers;
    private final UpstoxLogImporter upstox;
    private final FileStatusStore fileStatus;
    private final Path root;
    private final Charset charset;
    private final long quietMs;

    public CommonLogPoller(FyersLogImporter fyers, UpstoxLogImporter upstox,
            Environment env, FileStatusStore fileStatus) throws IOException {
        this.fyers = fyers;
        this.upstox = upstox;
        this.fileStatus = fileStatus;
        this.root = Path.of(env.getProperty("logs.root", "C:/log")).toAbsolutePath().normalize();
        this.charset = Charset.forName(env.getProperty("dpd1.log-charset", "UTF-8"));
        this.quietMs = env.getProperty("logs.quiet-ms", Long.class, 10000L);
        Files.createDirectories(root.resolve("inbox"));
        Files.createDirectories(root.resolve("processed"));
    }

    @Scheduled(fixedDelayString = "${logs.poll-ms:60000}")
    public void poll() {
        log.info("LOG scanning inbox: {}",root.resolve("inbox"));
        try (DirectoryStream<Path> files = Files.newDirectoryStream(root.resolve("inbox"))) {
            for (Path file : files) {
                try {
                    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                        || !file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".csv")) continue;
                    fileStatus.ready(2, file);
                    if (System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis() < quietMs) continue;
                    fileStatus.track(2, file, attempt -> {
                        switch (LogFileRouter.detect(file, charset)) {
                            case FYERS -> fyers.importFile(file, attempt);
                            case UPSTOX -> upstox.importFile(file, attempt);
                            case UNKNOWN -> {
                                attempt.retry("UNKNOWN_CLIENT_FORMAT");
                                log.warn("Unknown or ambiguous client CSV layout; input retained");
                            }
                        }
                    });
                } catch (Exception error) {
                    // Avoid printing customer JSON and SQL parameter values.
                    if(error instanceof com.example.dpd1.status.FileVersionStore.VersionConflict) log.error("Client log import deferred: {}",error.getMessage());
                    else if(error instanceof java.sql.SQLException sql) log.error("Client log import failed; SQLState={}, errorCode={}",sql.getSQLState(),sql.getErrorCode());
                    else log.error("Client log import failed; input retained; errorType={}", error.getClass().getSimpleName());
                }
            }
        } catch (IOException error) {
            log.error("Shared log scan failed; errorType={}", error.getClass().getSimpleName());
        }
    }
}
