package com.example.dpd1;

import java.nio.charset.StandardCharsets;
import java.util.*;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class Dpd1Store {

    private static final tools.jackson.databind.ObjectMapper JSON = new tools.jackson.databind.ObjectMapper();
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public Dpd1Store(JdbcTemplate jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    public void write(
            String id,
            String owner,
            long batch,
            List<Dpd1Reader.Record> records) {

        tx.executeWithoutResult(status -> {
            Map<String, Object> file = jdbc.queryForMap(
                    "SELECT next_batch,checkpoint_offset,owner_token,"
                            + "ingest_order,file_name,YEAR(created_at) AS registration_year "
                            + "FROM file_status WHERE reference_no=1 AND file_name=? FOR UPDATE",
                    id);

            if (!owner.equals(file.get("owner_token"))) {
                throw new IllegalStateException("File ownership changed");
            }

            long order = ((Number) file.get("ingest_order")).longValue();
            String filename = (String) file.get("file_name");
            String fileDate = Dpd1FileName.accountDate(filename,
                    ((Number) file.get("registration_year")).intValue());

            List<Object[]> rows = new ArrayList<>();
            Set<String> affectedBoids = new TreeSet<>();

            for (Dpd1Reader.Record r : records) {
                if (r.error != null) {
                    jdbc.update(
                            "INSERT INTO dpd1_reject"
                                    + "(file_name,record_offset,reason,raw_record) "
                                    + "VALUES(?,?,?,?) "
                                    + "ON DUPLICATE KEY UPDATE "
                                    + "reason=VALUES(reason),"
                                    + "raw_record=VALUES(raw_record)",
                            id, r.start, r.error, r.raw.toString());

                    continue;
                }

                for (Dpd1Reader.Change c : r.changes) {
                    String[] f = c.fields;

                    if (f[0].length() > 64
                            || f[1].length() > 64
                            || f[2].length() > 64) {
                        throw new IllegalArgumentException(
                                "Invalid change fields");
                    }

                    String key = fieldKey(f[0], f[1], f[2]);
                    String path = "$.\"" + key + "\"";

                    rows.add(new Object[]{
                            r.boid,
                            filename,
                            fileDate,
                            key,
                            f[0],
                            f[1],
                            f[2],
                            f[3],
                            f[4],
                            f[5],
                            id,
                            order,
                            c.offset,
                            mappingMetadata(c),
                            path + ".source_order",
                            order,
                            path + ".source_order",
                            order,
                            path + ".line_offset",
                            c.offset,
                            path,
                            path
                    });

                    affectedBoids.add(r.boid);
                }
            }

            // One account row per BOID and filename.
            // Offset checks prevent late workers from reverting newer lines.
            if (!rows.isEmpty()) {
                jdbc.batchUpdate(
                        "INSERT INTO dpd1_account"
                                + "(boid,file_name,file_date,data) "
                                + "VALUES(?,?,?,JSON_OBJECT(?,JSON_MERGE_PATCH(JSON_OBJECT("
                                + "'segment_code',?,"
                                + "'sequence_code',?,"
                                + "'field_code',?,"
                                + "'field_label',?,"
                                + "'old_value',?,"
                                + "'new_value',?,"
                                + "'source_file_id',?,"
                                + "'source_order',?,"
                                + "'line_offset',?),CAST(? AS JSON)))) "
                                + "ON DUPLICATE KEY UPDATE data=CASE WHEN "
                                + "COALESCE(CAST(JSON_UNQUOTE("
                                + "JSON_EXTRACT(data,?)) AS UNSIGNED),0)<? OR "
                                + "(COALESCE(CAST(JSON_UNQUOTE("
                                + "JSON_EXTRACT(data,?)) AS UNSIGNED),0)=? AND "
                                + "COALESCE(CAST(JSON_UNQUOTE("
                                + "JSON_EXTRACT(data,?)) AS UNSIGNED),0)<=?) "
                                + "THEN JSON_SET(data,?,"
                                + "JSON_EXTRACT(VALUES(data),?)) "
                                + "ELSE data END",
                        rows);

                String placeholders = String.join(
                        ",",
                        Collections.nCopies(affectedBoids.size(), "?"));

                List<Object> parameters = new ArrayList<>();
                parameters.add(id);
                parameters.addAll(affectedBoids);

                jdbc.update(
                        "INSERT INTO dpd1_account_file"
                                + "(account_id,file_name) "
                                + "SELECT account.id,account.file_name "
                                + "FROM dpd1_account AS account "
                                + "WHERE account.file_name=? "
                                + "AND account.boid IN (" + placeholders + ") "
                                + "ON DUPLICATE KEY UPDATE "
                                + "account_id=dpd1_account_file.account_id",
                        parameters.toArray());
            }

            long end = records.get(records.size() - 1).end;

            jdbc.update(
                    "INSERT INTO dpd1_batch"
                            + "(file_name,batch_no,end_offset) VALUES(?,?,?) "
                            + "ON DUPLICATE KEY UPDATE "
                            + "end_offset=VALUES(end_offset)",
                    id, batch, end);

            jdbc.update(
                    "DELETE FROM dpd1_batch_failure "
                            + "WHERE file_name=? AND batch_no=?",
                    id, batch);

            long next = ((Number) file.get("next_batch")).longValue();
            long offset =
                    ((Number) file.get("checkpoint_offset")).longValue();

            // Advance only through consecutively completed batches.
            for (;;) {
                List<Long> completed = jdbc.query(
                        "SELECT end_offset FROM dpd1_batch "
                                + "WHERE file_name=? AND batch_no=?",
                        (rs, n) -> rs.getLong(1),
                        id, next);

                if (completed.isEmpty()) {
                    break;
                }

                offset = completed.get(0);
                next++;
            }

            jdbc.update(
                    "UPDATE file_status "
                            + "SET checkpoint_offset=?,next_batch=? "
                            + "WHERE reference_no=1 AND file_name=? AND owner_token=?",
                    offset, next, id, owner);
        });
    }

    // Preserve variable-width source tokens in the existing JSON column; no DDL required.
    static String mappingMetadata(Dpd1Reader.Change change) {
        if (change.mappingStatus == null) return "{}";
        var metadata = JSON.createObjectNode();
        metadata.put("mapping_status", change.mappingStatus);
        metadata.put("field_count", change.rawFields.length);
        var raw = metadata.putArray("raw_fields");
        for (String value : change.rawFields) raw.add(value);
        return JSON.writeValueAsString(metadata);
    }

    public static String fieldKey(
            String segment,
            String sequence,
            String code) {

        return hex(segment) + "_" + hex(sequence) + "_" + hex(code);
    }

    private static String hex(String value) {
        StringBuilder result = new StringBuilder();

        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            result.append(String.format("%02x", b & 255));
        }

        return result.toString();
    }
}