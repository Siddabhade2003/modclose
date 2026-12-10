package com.example.dpd1.fyers;

import com.example.dpd1.status.FileStatusStore;
import com.example.dpd1.logs.LogArchive;
import com.example.dpd1.status.FileFingerprint;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.*;
import java.util.ArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public final class FyersLogImporter {
    private static final Logger log=LoggerFactory.getLogger(FyersLogImporter.class);
    private final FyersLogStore store;
    private final Path root;
    private final Charset charset;
    public FyersLogImporter(FyersLogStore store,Environment env) throws IOException {
        this.store=store;root=Path.of(env.getProperty("logs.root","C:/log")).toAbsolutePath().normalize();
        charset=Charset.forName(env.getProperty("dpd1.log-charset","UTF-8"));Files.createDirectories(root);
    }
    public void importFile(Path source,FileStatusStore.Attempt attempt) throws Exception {
        log.info("FYERS processing file: {}",source.getFileName());
        LogArchive.checkConflict(source,root.resolve("processed"));
        String name=source.getFileName().toString();if(name.length()>64)throw new IOException("Audit filename exceeds 64 characters");
        Path snapshot=Files.createTempFile(root,".fyers-",".tmp");
        try {
            Files.copy(source,snapshot,StandardCopyOption.REPLACE_EXISTING);
            String hash=FileFingerprint.sha256(snapshot);
            var rows=new ArrayList<FyersLogReader.AuditRecord>();
            new FyersLogReader().read(snapshot,charset,rows::add);
            if(!hash.equals(FileFingerprint.sha256(source)))throw new IOException("Input changed");
            long count=store.save(name,Files.size(snapshot),hash,rows,attempt);
            if(!hash.equals(FileFingerprint.sha256(source)))throw new IOException("Input changed after commit");
            LogArchive.move(source,root.resolve("processed"));attempt.completed(count);
            log.info("Fyers import completed; records={}",count);
        } finally {Files.deleteIfExists(snapshot);}
    }
}
