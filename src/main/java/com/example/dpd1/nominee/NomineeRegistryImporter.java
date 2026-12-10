package com.example.dpd1.nominee;

import com.example.dpd1.status.FileStatusStore;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="nominee.enabled",havingValue="true")
public final class NomineeRegistryImporter {
    private static final Logger log=LoggerFactory.getLogger(NomineeRegistryImporter.class);
    private final NomineeRegistryStore store;
    private final Path root;
    private final FileStatusStore fileStatus;
    private final long quietMs;
    public NomineeRegistryImporter(NomineeRegistryStore store,
        @Value("${nominee.root:C:/nomineeRegistry}") String root,
        @Value("${nominee.quiet-ms:10000}") long quietMs, FileStatusStore fileStatus) {
        this.fileStatus=fileStatus;
        this.store=store; this.root=Path.of(root).toAbsolutePath().normalize(); this.quietMs=quietMs;
    }
    @Scheduled(fixedDelayString="${nominee.poll-ms:60000}")
    public void poll() {
        log.info("NOMINEE REGISTRY scanning inbox: {}",root.resolve("inbox"));
        try {
            Path inbox=Files.createDirectories(root.resolve("inbox"));
            Files.createDirectories(root.resolve("processed"));
            try(DirectoryStream<Path> files=Files.newDirectoryStream(inbox)) {
                for(Path file:files) {
                    String name=file.getFileName().toString();
                    if(name.startsWith("~$")||!name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) continue;
                    try {
                        if (!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)) continue;
                        fileStatus.ready(3, file);
                        if (System.currentTimeMillis()-Files.getLastModifiedTime(file).toMillis()>=quietMs)
                            fileStatus.track(3, file, attempt -> { store.checkSchema(); importFile(file, attempt); });
                    } catch(Exception e) { report("import",e); }
                }
            }
        } catch(Exception e) { report("scan",e); }
    }
    private void importFile(Path file, FileStatusStore.Attempt attempt) throws Exception {
        com.example.dpd1.logs.LogArchive.checkConflict(file, root.resolve("processed"));
        // Input must be published atomically and not edited after publication.
        Path snapshot=Files.createTempFile(root,"nominee-",".tmp");
        try {
            Files.copy(file,snapshot,StandardCopyOption.REPLACE_EXISTING);
            String id=hash(snapshot);
            var rows=new NomineeRegistryReader().read(snapshot);
            if(!id.equals(hash(file))) throw new IOException("Input changed");
            boolean inserted=store.save(id,file.getFileName().toString(),rows,attempt);
            if(!id.equals(hash(file))) throw new IOException("Input changed after commit");
            com.example.dpd1.logs.LogArchive.move(file,root.resolve("processed"));
            attempt.completed((long) rows.size());
            log.info("Nominee registry completed; records={}, newFile={}",rows.size(),inserted);
        } finally { Files.deleteIfExists(snapshot); }
    }
    private static String hash(Path p) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new DigestInputStream(Files.newInputStream(p),md)) { in.transferTo(OutputStream.nullOutputStream()); }
        return HexFormat.of().formatHex(md.digest());
    }
    private static void report(String stage,Exception e) {
        // Do not expose customer data or SQL parameter values in logs.
        if(e instanceof NomineeRegistryReader.InvalidWorkbook) log.error("Nominee {} failed; input retained; {}",stage,e.getMessage());
        else if(e instanceof com.example.dpd1.status.FileVersionStore.VersionConflict) log.error("{}",e.getMessage());
        else if(e instanceof SQLException s) {
            if(s.getMessage()!=null&&s.getMessage().startsWith("Nominee prerequisite missing:")) log.error("{}",s.getMessage());
            else log.error("Nominee {} failed; input retained; SQLState={}, errorCode={}",stage,s.getSQLState(),s.getErrorCode());
        } else log.error("Nominee {} failed; input retained; errorType={}",stage,e.getClass().getSimpleName());
    }
}
