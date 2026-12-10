package com.example.dpd1.fyers;

import java.sql.*;
import java.util.List;
import com.example.dpd1.status.FileStatusStore;
import com.example.dpd1.status.FileVersionStore;
import org.springframework.stereotype.Component;

@Component
public final class FyersLogStore {
    private static final String INSERT_AUDIT="INSERT INTO dpd1_audit_log(file_name,record_number,client_id,boid,pan,section,change_type,field_name,log_created_at,log_completed_at,old_value,new_value) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)";
    public long save(String fileName,long size,String hash,List<FyersLogReader.AuditRecord> rows,FileStatusStore.Attempt attempt) throws Exception {
        attempt.prepare(hash,rows.size());
        Connection c=attempt.connection();
        FileVersionStore.requireDetailTriggers(c);
        FileVersionStore.requireClient(c,false,fileName);
        if(FileVersionStore.count(c,"SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE() AND event_object_table='dpd1_log_file' AND trigger_name IN ('registry_dpd1_log_file_ai','file_data_fyers_au')")!=2)
            throw new FileVersionStore.VersionConflict("Required Fyers registry/data triggers missing");
        try(PreparedStatement p=c.prepareStatement("INSERT INTO dpd1_log_file(file_name,file_size) VALUES(?,?) ON DUPLICATE KEY UPDATE file_size=VALUES(file_size)")) {p.setString(1,fileName);p.setLong(2,size);p.executeUpdate();}
        try(PreparedStatement p=c.prepareStatement("UPDATE dpd1_log_file SET status='RUNNING',attempts=LEAST(CAST(attempts AS SIGNED)+1,2147483647),last_error=NULL WHERE file_name=?")){p.setString(1,fileName);p.executeUpdate();}
        if(attempt.offset()==0) {
            // First batch (or legacy file): rebuild the source rows atomically with first checkpoint.
            try(PreparedStatement p=c.prepareStatement("DELETE FROM dpd1_audit_log WHERE file_name=?")){p.setString(1,fileName);p.executeUpdate();}
        }
        try(PreparedStatement p=c.prepareStatement(INSERT_AUDIT)) {
            while(attempt.offset()<rows.size()) {
                int end=attempt.offset()+Math.min(attempt.batchSize(),rows.size()-attempt.offset());
                for(int i=attempt.offset();i<end;i++) {
                    var r=rows.get(i);
                    p.setString(1,fileName);p.setLong(2,r.rowNumber());p.setString(3,r.clientId());p.setString(4,r.boid());p.setString(5,r.pan());p.setString(6,r.section());p.setString(7,r.changeType());p.setString(8,r.fieldName());p.setTimestamp(9,r.createdAt());p.setTimestamp(10,r.completedAt());p.setString(11,r.oldValue());p.setString(12,r.newValue());p.addBatch();
                }
                p.executeBatch();p.clearBatch();
                attempt.advance(end);
            }
        }
        try(PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM dpd1_audit_log WHERE file_name=?")) {p.setString(1,fileName);try(ResultSet rs=p.executeQuery()){if(!rs.next()||rs.getLong(1)!=rows.size())throw new SQLException("Fyers row count mismatch");}}
        // The existing AFTER UPDATE trigger materializes file_data_records/file_data here.
        try(PreparedStatement p=c.prepareStatement("UPDATE dpd1_log_file SET status='COMPLETED',rows_imported=?,last_error=NULL,owner_token=NULL WHERE file_name=?")) {p.setLong(1,rows.size());p.setString(2,fileName);p.executeUpdate();}
        long registryId=FileVersionStore.registryId(c,"dpd1_log_file",fileName,fileName,2);
        if(FileVersionStore.count(c,"SELECT COUNT(*) FROM file_data_records WHERE file_registry_id=?",registryId)!=rows.size()) throw new SQLException("Fyers detail count mismatch");
        FileVersionStore.update(c,"UPDATE file_registry SET total_records=? WHERE id=?",rows.size(),registryId);
        attempt.imported();return rows.size();
    }
}
