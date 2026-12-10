package com.example.dpd1.ddpi;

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
@ConditionalOnProperty(name="ddpi.enabled",havingValue="true")
public final class DdpiRegistryImporter {
    private static final Logger log=LoggerFactory.getLogger(DdpiRegistryImporter.class);
    private final DdpiRegistryStore store;
    private final Path root;
    private final FileStatusStore fileStatus;
    private final long quietMs;
    public DdpiRegistryImporter(DdpiRegistryStore store,
        @Value("${ddpi.root:C:/ddpiRegistry}") String root,
        @Value("${ddpi.quiet-ms:10000}") long quietMs, FileStatusStore fileStatus) {
        this.fileStatus=fileStatus;
        this.store=store; this.root=Path.of(root).toAbsolutePath().normalize(); this.quietMs=quietMs;
    }
    @Scheduled(fixedDelayString="${ddpi.poll-ms:60000}")
    public void poll() {
        log.info("DDPI scanning inbox: {}",root.resolve("inbox"));
        try {
            Path inbox=Files.createDirectories(root.resolve("inbox"));
            Files.createDirectories(root.resolve("processed"));
            try(DirectoryStream<Path> files=Files.newDirectoryStream(inbox)) {
                for(Path file:files) {
                    String name=file.getFileName().toString();
                    if(name.startsWith("~$")||!(name.toLowerCase(Locale.ROOT).endsWith(".xlsx")||name.toLowerCase(Locale.ROOT).endsWith(".xls"))) continue;
                    try {
                        if (!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)) continue;
                        fileStatus.ready(4, file);
                        if (System.currentTimeMillis()-Files.getLastModifiedTime(file).toMillis()>=quietMs)
                            fileStatus.track(4, file, attempt -> { store.checkSchema(); importFile(file, attempt); });
                    } catch(Exception e) { report("import",e); }
                }
            }
        } catch(Exception e) { report("scan",e); }
    }
    private void importFile(Path file, FileStatusStore.Attempt attempt) throws Exception {
        com.example.dpd1.logs.LogArchive.checkConflict(file, root.resolve("processed"));
        // Input must be published atomically and not edited after publication.
        Path snapshot=Files.createTempFile(root,"ddpi-",".tmp");
        try {
            Files.copy(file,snapshot,StandardCopyOption.REPLACE_EXISTING);
            String id=hash(snapshot);
            var rows=new DdpiRegistryReader().read(snapshot);
            if(!id.equals(hash(file))) throw new IOException("Input changed");
            boolean inserted=store.save(id,file.getFileName().toString(),rows,attempt);
            if(!id.equals(hash(file))) throw new IOException("Input changed after commit");
            com.example.dpd1.logs.LogArchive.move(file,root.resolve("processed"));
            attempt.completed((long) rows.size());
            log.info("Ddpi registry completed; records={}, newFile={}",rows.size(),inserted);
        } finally { Files.deleteIfExists(snapshot); }
    }
    private static String hash(Path p) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new DigestInputStream(Files.newInputStream(p),md)) { in.transferTo(OutputStream.nullOutputStream()); }
        return HexFormat.of().formatHex(md.digest());
    }
    private static void report(String stage,Exception e) {
        // Do not expose customer data or SQL parameter values in logs.
        if(e instanceof DdpiRegistryReader.InvalidWorkbook) log.error("Ddpi {} failed; input retained; {}",stage,e.getMessage());
        else if(e instanceof com.example.dpd1.status.FileVersionStore.VersionConflict) log.error("{}",e.getMessage());
        else if(e instanceof SQLException s) {
            if(s.getMessage()!=null&&s.getMessage().startsWith("Ddpi prerequisite missing:")) log.error("{}",s.getMessage());
            else log.error("Ddpi {} failed; input retained; SQLState={}, errorCode={}",stage,s.getSQLState(),s.getErrorCode());
        } else log.error("Ddpi {} failed; input retained; errorType={}",stage,e.getClass().getSimpleName());
    }
}
