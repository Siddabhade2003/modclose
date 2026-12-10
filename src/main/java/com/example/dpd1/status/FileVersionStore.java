package com.example.dpd1.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.util.HexFormat;

/** Stable metadata identity by source + original filename; content hash lives in file_status. */
public final class FileVersionStore {
    private FileVersionStore() { }
    public static final class VersionConflict extends SQLException {
        public VersionConflict(String message) { super(message,"45000"); }
    }
    public enum Source {
        // Historical source labels only; none of these physical metadata tables is required.
        UPSTOX("upstox_log_file","LOG",2),
        NOMINEE("nominee_registry_file","NOMINEE_REGISTRY",3),
        DDPI("ddpi_registry_file","DDPI_REGISTRY",4);
        final String table,type;
        final int reference;
        Source(String table,String type,int reference){this.table=table;this.type=type;this.reference=reference;}
    }
    public record Identity(String sourceId,long registryId,boolean inserted) {}

    public static int update(Connection c,String sql,Object... args) throws SQLException {
        try(PreparedStatement p=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
            return p.executeUpdate();
        }
    }
    public static long count(Connection c,String sql,Object... args) throws SQLException {
        try(PreparedStatement p=c.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
            try(ResultSet r=p.executeQuery()) {
                if(!r.next())throw new SQLException("Missing count result");
                return r.getLong(1);
            }
        }
    }
    /** Check deletion synchronization before any file contribution can be replaced. */
    public static void requireDetailTriggers(Connection c) throws SQLException {
        if(count(c,"SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE() AND event_object_table='file_data_records' AND trigger_name IN ('file_data_registry_bi','file_data_registry_bu','boid_detail_ai','boid_detail_au','boid_detail_ad')")!=5)
            throw new VersionConflict("Required BOID insert/update/delete triggers missing");
    }
    /** Do not replace a Fyers archive with an Upstox file (or vice versa). */
    public static void requireClient(Connection c,boolean upstox,String name) throws SQLException {
        String own=upstox?Source.UPSTOX.table:"dpd1_log_file";
        // Both clients share reference 2 and the same processed directory.
        // file_registry is authoritative for Upstox, even after its old tables are dropped.
        if(count(c,"SELECT COUNT(*) FROM file_registry WHERE reference_no=2 AND LOWER(file_name)=LOWER(?) AND source_table<>?",name,own)>0)
            throw new VersionConflict("Filename belongs to a different log client");
        if(count(c,"SELECT COUNT(*) FROM file_registry WHERE reference_no=2 AND source_table=? AND LOWER(file_name)=LOWER(?) AND BINARY file_name<>BINARY ?",own,name,name)>0)
            throw new VersionConflict("Filename case differs from existing registry");
        if(upstox && count(c,"SELECT COUNT(*) FROM dpd1_log_file WHERE LOWER(file_name)=LOWER(?)",name)>0)
            throw new VersionConflict("Filename belongs to Fyers");
        if(!upstox && count(c,"SELECT COUNT(*) FROM dpd1_log_file WHERE LOWER(file_name)=LOWER(?) AND BINARY file_name<>BINARY ?",name,name)>0)
            throw new VersionConflict("Filename case differs from existing Fyers source");
    }
    public static long registryId(Connection c,String table,String id,String name,int ref) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("SELECT id,file_name,reference_no FROM file_registry WHERE source_table=? AND source_id=? FOR UPDATE")) {
            p.setString(1,table);p.setString(2,id);
            try(ResultSet r=p.executeQuery()) {
                if(!r.next() || !name.equals(r.getString(2)) || r.getInt(3)!=ref)
                    throw new VersionConflict("Missing or inconsistent file_registry mapping");
                long registryId=r.getLong(1);
                if(r.next()) throw new VersionConflict("Multiple registry mappings for one source");
                return registryId;
            }
        }
    }
    /** Resolve all three sources directly in file_registry. Keep legacy source labels and IDs. */
    public static Identity open(Connection c,Source source,String name,String hash,int total,int offset) throws Exception {
        requireDetailTriggers(c);
        if(source==Source.UPSTOX) requireClient(c,true,name);
        String tag=source.table;
        // Match source type + filename, including case conflicts. FileStatusStore serializes writers.
        try(PreparedStatement p=c.prepareStatement("SELECT id,source_id,file_name,source_table FROM file_registry WHERE reference_no=? AND LOWER(file_name)=LOWER(?) FOR UPDATE")) {
            p.setInt(1,source.reference);p.setString(2,name);
            try(ResultSet r=p.executeQuery()) {
                if(r.next()) {
                    long rid=r.getLong(1);String id=r.getString(2);
                    if(!name.equals(r.getString(3)) || !tag.equals(r.getString(4)) || r.next())
                        throw new VersionConflict("Ambiguous existing registry filename or source");
                    if(registryId(c,tag,id,name,source.reference)!=rid)
                        throw new VersionConflict("Inconsistent registry identity");
                    return new Identity(id,rid,false);
                }
            }
        }
        // Also reject a malformed mapping with the same label but wrong reference number.
        if(count(c,"SELECT COUNT(*) FROM file_registry WHERE source_table=? AND LOWER(file_name)=LOWER(?)",tag,name)>0)
            throw new VersionConflict("Registry filename has inconsistent reference number");
        if(offset!=0) throw new VersionConflict("Checkpoint has no registry metadata");
        String id=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(("filename-v1\0"+tag+"\0"+name).getBytes(StandardCharsets.UTF_8)));
        update(c,"INSERT INTO file_registry(file_name,file_type,file_date,total_records,source_table,source_id) VALUES(?,?,NULL,?,?,?)",name,source.type,total,tag,id);
        return new Identity(id,registryId(c,tag,id,name,source.reference),true);
    }
    public static void updateCounts(Connection c,Source source,Identity identity,int count) throws SQLException {
        update(c,"UPDATE file_registry SET total_records=? WHERE id=?",count,identity.registryId());
    }
    /** Explicit deletion fires boid_detail_ad; cascade deletion would not fire MySQL triggers. */
    public static void clearDetails(Connection c,long registryId) throws SQLException {
        update(c,"DELETE FROM file_data_records WHERE file_registry_id=?",registryId);
    }
}
