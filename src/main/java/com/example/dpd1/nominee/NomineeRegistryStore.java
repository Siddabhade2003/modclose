package com.example.dpd1.nominee;

import java.sql.*;
import com.example.dpd1.status.FileVersionStore;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Registers each file once and writes through the existing BOID detail triggers. */
@Service
public final class NomineeRegistryStore {
    private final DataSource ds;
    private final ObjectMapper mapper=new ObjectMapper();
    public NomineeRegistryStore(DataSource ds) { this.ds=ds; }

    public void checkSchema() throws SQLException {
        try(Connection c=ds.getConnection()) {
            requireCount(c,"SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_registry' AND column_name IN ('id','reference_no','file_name','file_type','file_date','total_records','source_table','source_id')",8,"file_registry columns");
            requireCount(c,"SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data_records' AND column_name IN ('id','file_registry_id','reference_no','boid','source_record_key','nominee_registry')",6,"file_data_records columns");
            requireCount(c,"SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name IN ('boid','reference_no','nominee_registry')",3,"file_data columns");
            requireCount(c,"SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='file_data' AND column_name='file_registry_ids'",0,"apply registry ID removal migration first");
            requireCount(c,"SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='file_data' AND index_name='PRIMARY' AND column_name='boid'",1,"BOID primary key");
            requireCount(c,"SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE() AND event_object_table='file_data_records' AND trigger_name IN ('file_data_registry_bi','boid_detail_ai')",2,"BOID detail insert triggers");
        }
    }
    private static void requireCount(Connection c,String sql,int expected,String label) throws SQLException {
        try(Statement s=c.createStatement(); ResultSet rs=s.executeQuery(sql)) {
            if(!rs.next()||rs.getInt(1)!=expected) throw new SQLException("Nominee prerequisite missing: "+label,"45000");
        }
    }
    public boolean save(String hash,String fileName,List<NomineeRegistryReader.Nominee> rows,
            com.example.dpd1.status.FileStatusStore.Attempt attempt) throws Exception {
        attempt.prepare(hash,rows.size());
        Connection c=attempt.connection();
        var identity=FileVersionStore.open(c,FileVersionStore.Source.NOMINEE,fileName,hash,rows.size(),attempt.offset());
        long registryId=identity.registryId();
        if(attempt.offset()==0) {
            FileVersionStore.clearDetails(c,registryId);
        }
        // Registration and first batch are in the same transaction.
        try(PreparedStatement p=c.prepareStatement("INSERT INTO file_data_records(file_registry_id,source_record_key,boid,nominee_registry) VALUES(?,?,?,?)")) {
            while(attempt.offset()<rows.size()) {
                int end=attempt.offset()+Math.min(attempt.batchSize(),rows.size()-attempt.offset());
                for(int i=attempt.offset();i<end;i++) {
                    var r=rows.get(i);
                        var data=mapper.createObjectNode();
                        data.put("boid",r.boid()); data.put("nomineeName",r.nomineeName());
                        if(r.dob()==null) data.putNull("dob"); else data.put("dob",r.dob());
                        data.put("relationship",r.relationship());
                        p.setLong(1,registryId); p.setString(2,"row:"+r.rowNumber());
                        p.setString(3,r.boid()); p.setString(4,mapper.writeValueAsString(data));
                    p.addBatch();
                }
                p.executeBatch();p.clearBatch();
                attempt.advance(end);
            }
        }
        if(FileVersionStore.count(c,"SELECT COUNT(*) FROM file_data_records WHERE file_registry_id=?",registryId)!=rows.size())
            throw new SQLException("Registry detail count mismatch");
        verifyRows(c,registryId,rows.size());
        FileVersionStore.updateCounts(c,FileVersionStore.Source.NOMINEE,identity,rows.size());
        attempt.imported();return identity.inserted();
    }
    private static void verifyRows(Connection c,long registryId,int expected) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("""
            SELECT COUNT(*) FROM file_data_records d JOIN file_data b ON b.boid=d.boid
            WHERE d.file_registry_id=? AND d.reference_no=3
              AND JSON_CONTAINS_PATH(b.nominee_registry,'one',CONCAT('$.',JSON_QUOTE(CAST(d.id AS CHAR)),'.value'))=1
            """)) {
            p.setLong(1,registryId);
            try(ResultSet rs=p.executeQuery()) {
                if(!rs.next()||rs.getLong(1)!=expected) throw new SQLException("Nominee BOID synchronization incomplete","45000");
            }
        }
    }
}
