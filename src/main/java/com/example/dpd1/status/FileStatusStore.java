package com.example.dpd1.status;

import java.nio.file.*;
import java.sql.*;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Serializes non-DPD1 imports across JVMs. Every batch shares the status JDBC transaction. */
@Component
public final class FileStatusStore {
    private static final String LOCK = "dpd1-common-import-checkpoint-v2";
    private final JdbcTemplate jdbc;
    private final DataSource ds;
    private final int batchSize;
    public FileStatusStore(JdbcTemplate jdbc, DataSource ds,
            @Value("${processing.batch-size:500}") int batchSize) {
        if (batchSize < 1) throw new IllegalArgumentException("batch-size must be positive");
        this.jdbc=jdbc; this.ds=ds; this.batchSize=batchSize;
    }
    public void ready(int ref, Path file) throws Exception {
        if(ref<2 || ref>5) throw new IllegalArgumentException("Invalid reference");
        String name=file.getFileName().toString();
        // Windows archives are case insensitive. Do not let case-only variants create new file identities.
        Integer aliases=jdbc.queryForObject("SELECT COUNT(*) FROM file_status WHERE reference_no=? AND LOWER(file_name)=LOWER(?) AND BINARY file_name<>BINARY ?",Integer.class,ref,name,name);
        if(aliases!=null && aliases>0) throw new java.io.IOException("Filename case differs from an existing registration");
        jdbc.update("INSERT INTO file_status(reference_no,file_name,file_size,status,attempts) VALUES(?,?,?,'READY',0) ON DUPLICATE KEY UPDATE id=file_status.id",ref,name,Files.size(file));
        jdbc.update("UPDATE file_status SET ingest_order=id WHERE reference_no=? AND file_name=? AND ingest_order IS NULL",ref,name);
    }
    @FunctionalInterface public interface ImportAction { void run(Attempt a) throws Exception; }
    public void track(int ref, Path file, ImportAction action) throws Exception {
        ready(ref,file);
        try(Connection c=ds.getConnection()) {
            try(PreparedStatement s=c.prepareStatement("SELECT GET_LOCK(?,0)")) {
                s.setString(1,LOCK);
                try(ResultSet r=s.executeQuery()) { if(!r.next()||r.getInt(1)!=1) return; }
            }
            try {
                c.setAutoCommit(false);
                String name=file.getFileName().toString(), owner=UUID.randomUUID().toString();
                Attempt a=new Attempt(c,ref,name,owner);
                a.update("UPDATE file_status SET status='RUNNING', attempts=COALESCE(attempts,0)+1, owner_token=?, file_size=?, last_error=NULL, updated_at=CURRENT_TIMESTAMP WHERE reference_no=? AND file_name=?",owner,Files.size(file),ref,name);
                c.commit();
                try {
                    action.run(a);
                    if(!a.finished) a.retry("DEFERRED");
                } catch(Exception error) {
                    try {
                        c.rollback();
                        // If the archive succeeded but the final SQL failed, retain IMPORTED.
                        if(!a.finished && Files.exists(file)) {
                            String reason=error instanceof java.sql.SQLException se
                                ? "SQLState="+se.getSQLState()+", errorCode="+se.getErrorCode()
                                : error.getClass().getSimpleName();
                            if(error instanceof FileVersionStore.VersionConflict) reason=error.getMessage();
                            a.retry(reason);
                        }
                    } catch(Exception statusError) { error.addSuppressed(statusError); }
                    throw error;
                }
            } finally {
                try { c.rollback(); } finally {
                    try(PreparedStatement s=c.prepareStatement("SELECT RELEASE_LOCK(?)")) { s.setString(1,LOCK); s.executeQuery().close(); }
                }
            }
        }
    }
    public final class Attempt {
        private final Connection c;
        private final int ref;
        private final String name,owner;
        private int offset;
        private long nextBatch;
        private int total;
        private boolean finished;
        private Attempt(Connection c,int ref,String name,String owner){this.c=c;this.ref=ref;this.name=name;this.owner=owner;}
        public Connection connection(){return c;}
        public int offset(){return offset;}
        public int total(){return total;}
        public int batchSize(){return batchSize;}
        private int update(String sql,Object... args) throws SQLException {
            try(PreparedStatement s=c.prepareStatement(sql)) {
                for(int i=0;i<args.length;i++) s.setObject(i+1,args[i]);
                return s.executeUpdate();
            }
        }
        private void owned(String sql,Object... args) throws SQLException {
            if(update(sql,args)!=1) throw new SQLException("File status ownership lost");
        }
        /** Pin validated input content. Never resume a different file at an old offset. */
        public void prepare(String hash,int count) throws SQLException {
            if(count<0) throw new SQLException("Invalid record count");
            total=count;
            try(PreparedStatement s=c.prepareStatement("SELECT content_sha256,checkpoint_offset,next_batch,total_records FROM file_status WHERE reference_no=? AND file_name=? AND owner_token=? FOR UPDATE")) {
                s.setInt(1,ref);s.setString(2,name);s.setString(3,owner);
                try(ResultSet r=s.executeQuery()) {
                    if(!r.next()) throw new SQLException("File status ownership lost");
                    String previous=r.getString(1);
                    boolean same = hash.equals(previous) && r.getLong(4)==count;
                    offset=same?Math.toIntExact(r.getLong(2)):0;
                    nextBatch=same?r.getLong(3):0;
                    if(previous!=null && !same) {
                        org.slf4j.LoggerFactory.getLogger(FileStatusStore.class)
                            .info("Changed file version; resetting checkpoint; reference={}, file={}",ref,name);
                    }
                }
            }
            if(offset<0||offset>total) throw new SQLException("Invalid stored checkpoint");
            // Filename is the identity. Another filename may independently contribute identical content.
            owned("UPDATE file_status SET content_sha256=?,total_records=?,checkpoint_offset=?,processed_records=?,next_batch=? WHERE reference_no=? AND file_name=? AND owner_token=?",hash,total,offset,offset,nextBatch,ref,name,owner);
            // Do not commit the new fingerprint separately from source cleanup/first batch.
            // If cleanup or the first batch fails, both the previous version and checkpoint survive.
        }
        /** Repair a historical full checkpoint whose source membership is incomplete. */
        public void restartFromZero() throws SQLException {
            owned("UPDATE file_status SET checkpoint_offset=0,processed_records=0,next_batch=0 WHERE reference_no=? AND file_name=? AND owner_token=?",ref,name,owner);
            offset=0;nextBatch=0;
        }
        /** Call only after the batch writes, on THIS connection. Commit both or neither. */
        public void advance(int end) throws SQLException {
            if(end<=offset||end>total)throw new SQLException("Invalid batch checkpoint");
            long next=nextBatch+1;
            owned("UPDATE file_status SET checkpoint_offset=?,processed_records=?,next_batch=? WHERE reference_no=? AND file_name=? AND owner_token=?",end,end,next,ref,name,owner);
            c.commit();offset=end;nextBatch=next;
        }
        /** Existing, fully verified pre-patch import: batch history is not fabricated. */
        public void historicalDuplicate() throws SQLException {
            if(offset!=0)throw new SQLException("Cannot replace a partial checkpoint");
            owned("UPDATE file_status SET checkpoint_offset=?,processed_records=?,next_batch=0 WHERE reference_no=? AND file_name=? AND owner_token=?",total,total,ref,name,owner);
            c.commit();offset=total;nextBatch=0;
        }
        public void imported() throws SQLException {
            if(offset!=total)throw new SQLException("Records still pending");
            owned("UPDATE file_status SET status='IMPORTED',last_error=NULL WHERE reference_no=? AND file_name=? AND owner_token=?",ref,name,owner);
            c.commit();
        }
        public void completed(Long count) throws SQLException {
            if(count==null||count!=total||offset!=total)throw new SQLException("Incomplete import");
            owned("UPDATE file_status SET status='COMPLETED',owner_token=NULL,last_error=NULL WHERE reference_no=? AND file_name=? AND owner_token=? AND status='IMPORTED'",ref,name,owner);
            c.commit();finished=true;
        }
        public void retry(String reason) throws SQLException {
            c.rollback();
            owned("UPDATE file_status SET status='RETRY',last_error=?,owner_token=NULL WHERE reference_no=? AND file_name=? AND owner_token=?",reason,ref,name,owner);
            c.commit();finished=true;
        }
    }
}
