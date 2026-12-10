package com.example.dpd1.pdf;

import com.example.dpd1.logs.LogArchive;
import com.example.dpd1.status.FileFingerprint;
import com.example.dpd1.status.FileStatusStore;
import com.secmark.scrapper.BlobTriggerFunction;
import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="pdf.enabled",havingValue="true")
public final class PdfParserImporter {
    private static final Logger log=LoggerFactory.getLogger(PdfParserImporter.class);
    private static final int REFERENCE=5;
    private final Path root;
    private final long quietMs,maxBytes;
    private final FileStatusStore status;
    private final PdfParserStore store;
    public PdfParserImporter(FileStatusStore status,PdfParserStore store,
            @Value("${pdf.root:./modclose/pdf}") String root,
            @Value("${pdf.quiet-ms:10000}") long quietMs,
            @Value("${pdf.max-bytes:52428800}") long maxBytes) {
        if (quietMs<0 || maxBytes<1 || maxBytes>Integer.MAX_VALUE-8) throw new IllegalArgumentException("Invalid PDF importer limits");
        this.status=status; this.store=store; this.root=Path.of(root).toAbsolutePath().normalize();
        this.quietMs=quietMs; this.maxBytes=maxBytes;
    }
    @Scheduled(fixedDelayString="${pdf.poll-ms:60000}")
    public void poll() {
        try {
            Path inbox=Files.createDirectories(root.resolve("inbox"));
            Files.createDirectories(root.resolve("processed"));
            try(DirectoryStream<Path> files=Files.newDirectoryStream(inbox)) {
                for(Path file:files) {
                    if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS) || !file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf")) continue;
                    try {
                        status.ready(REFERENCE,file);
                        if(System.currentTimeMillis()-Files.getLastModifiedTime(file).toMillis()>=quietMs)
                            status.track(REFERENCE,file,attempt -> importFile(file,attempt));
                    } catch(Exception e) { log.error("PDF import failed; input retained if not archived; errorType={}",e.getClass().getSimpleName()); }
                }
            }
        } catch(Exception e) { log.error("PDF inbox scan failed; errorType={}",e.getClass().getSimpleName()); }
    }
    private void importFile(Path file,FileStatusStore.Attempt attempt) throws Exception {
        String name=file.getFileName().toString();
        if(Files.size(file)>maxBytes) throw new IOException("PDF exceeds configured size limit");
        LogArchive.checkConflict(file,root.resolve("processed"));
        // Work on a snapshot; require atomic publication of complete PDFs to inbox.
        Path snapshot=Files.createTempFile(root,"pdf-",".tmp");
        try {
            Files.copy(file,snapshot,StandardCopyOption.REPLACE_EXISTING);
            if(Files.size(snapshot)>maxBytes) throw new IOException("PDF exceeds configured size limit");
            String hash=FileFingerprint.sha256(snapshot);
            var result=new BlobTriggerFunction().parseLocalDetailed(name,Files.readAllBytes(snapshot),"");
            if(!hash.equals(FileFingerprint.sha256(file))) throw new IOException("Input changed");
            store.save(name,hash,result,attempt);
            if(!hash.equals(FileFingerprint.sha256(file))) throw new IOException("Input changed after commit");
            LogArchive.movePreservingVersions(file,root.resolve("processed"));
            attempt.completed(1L);
            log.info("PDF parsing completed; records=1");
        } finally { Files.deleteIfExists(snapshot); }
    }
}
