package com.example.dpd1.upstox;

import java.sql.*;
import tools.jackson.databind.*;
import tools.jackson.databind.node.ArrayNode;
import com.example.dpd1.status.FileStatusStore;
import com.example.dpd1.status.FileVersionStore;

@org.springframework.stereotype.Service
public final class UpstoxLogStore {
    // Use the same MySQL extraction routine as the retired BEFORE INSERT trigger.
    private static final String INSERT = "INSERT INTO file_data_records "
        + "(file_registry_id,source_record_key,boid,ucc,`log`,log_old_value,log_new_value) "
        + "VALUES (?,?,?,?,CAST(? AS JSON),upstox_extract_value(CAST(? AS JSON),'old'),upstox_extract_value(CAST(? AS JSON),'new'))";

    public boolean save(String hash,String fileName,ArrayNode records,FileStatusStore.Attempt attempt) throws Exception {
        Connection c=attempt.connection();
        if(FileVersionStore.count(c,"SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema=DATABASE() AND routine_type='FUNCTION' AND routine_name='upstox_extract_value'")!=1)
            throw new FileVersionStore.VersionConflict("Required upstox_extract_value function missing");
        // Require the legacy migration/retirement before any direct writes, preventing stale parallel copies.
        if(FileVersionStore.count(c,"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ('upstox_log_file','upstox_modification_log')")!=0)
            throw new FileVersionStore.VersionConflict("Run the guarded Upstox table retirement migration first");
        attempt.prepare(hash,records.size());
        var identity=FileVersionStore.open(c,FileVersionStore.Source.UPSTOX,fileName,hash,records.size(),attempt.offset());
        long registryId=identity.registryId();
        // Each committed batch has exactly one detail row per validated request ID.
        // If a historical checkpoint does not match the detail membership, rebuild this file only.
        if(attempt.offset()>0 && !prefixMatches(c,registryId,records,attempt.offset()))
            attempt.restartFromZero();
        if(attempt.offset()==0) FileVersionStore.clearDetails(c,registryId);
        ObjectMapper mapper=new ObjectMapper();
        try(PreparedStatement p=c.prepareStatement(INSERT)) {
            while(attempt.offset()<records.size()) {
                int end=attempt.offset()+Math.min(attempt.batchSize(),records.size()-attempt.offset());
                for(int i=attempt.offset();i<end;i++) {
                    JsonNode n=records.get(i);
                    String json=mapper.writeValueAsString(n);
                    p.setLong(1,registryId);p.setString(2,n.path("requestId").asText());
                    p.setString(3,n.path("boid").asText());p.setString(4,n.path("ucc").asText());
                    p.setString(5,json);p.setString(6,json);p.setString(7,json);p.addBatch();
                }
                p.executeBatch();p.clearBatch();attempt.advance(end);
            }
        }
        if(!prefixMatches(c,registryId,records,records.size()))
            throw new SQLException("Upstox BOID detail membership mismatch");
        FileVersionStore.updateCounts(c,FileVersionStore.Source.UPSTOX,identity,records.size());
        attempt.imported();return identity.inserted();
    }

    private static boolean prefixMatches(Connection c,long registryId,ArrayNode records,int end) throws SQLException {
        // Compare request IDs, BOID and UCC; input SHA-256 pins the source content.
        var expected=new java.util.HashMap<String,JsonNode>();
        for(int i=0;i<end;i++) {
            JsonNode n=records.get(i);expected.put(n.path("requestId").asText(),n);
        }
        try(PreparedStatement p=c.prepareStatement("SELECT source_record_key,boid,ucc,`log` FROM file_data_records WHERE file_registry_id=?")) {
            p.setLong(1,registryId);
            try(ResultSet r=p.executeQuery()) {
                while(r.next()) {
                    JsonNode n=expected.remove(r.getString(1));
                    if(n==null || !n.path("boid").asText().equals(r.getString(2)) || !n.path("ucc").asText().equals(r.getString(3)))return false;
                    // JSON structural equality may differ for numeric node types on MySQL round-trip.
                    // The request membership and SHA-256 are authoritative; require payload presence.
                    if(r.getString(4)==null)return false;
                }
            }
        }
        return expected.isEmpty();
    }
}
