package com.example.dpd1;

import java.io.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class Dpd1Poller {

    private static final Logger log =
            LoggerFactory.getLogger(Dpd1Poller.class);

    private final JdbcTemplate jdbc;
    private final DataSource dataSource;
    private final Dpd1Store store;
    private final Dpd1Metrics metrics;
    private final Path root;
    private final Charset charset;
    private final int batchAttempts;
    private final int streamAttempts;
    private final long quietMs;

    public Dpd1Poller(
            JdbcTemplate jdbc,
            DataSource ds,
            Dpd1Store store,
            Dpd1Metrics metrics,
            Environment env) throws IOException {

        this.jdbc = jdbc;
        this.dataSource = ds;
        this.store = store;
        this.metrics = metrics;

        root = Path.of(env.getProperty("dpd1.root", "C:/ddp1"))
                .toAbsolutePath()
                .normalize();

        charset = Charset.forName(
                env.getProperty("dpd1.charset", "UTF-8"));

        batchAttempts = positive(env, "dpd1.batch-attempts", 3);
        streamAttempts = positive(env, "dpd1.stream-attempts", 3);
        quietMs = env.getProperty(
                "dpd1.quiet-ms", Long.class, 10000L);

        for (String dir : new String[]{"inbox", "processed"}) {
            Files.createDirectories(root.resolve(dir));
        }
    }

    private static int positive(
            Environment env,
            String key,
            int fallback) {

        int n = env.getProperty(key, Integer.class, fallback);

        if (n < 1) {
            throw new IllegalArgumentException(
                    key + " must be positive");
        }

        return n;
    }

    @Scheduled(fixedDelayString = "${dpd1.poll-ms:60000}")
    public void poll() {
        log.info("DPD1 scanning inbox: {}",root.resolve("inbox"));
        try (DirectoryStream<Path> files =
                     Files.newDirectoryStream(root.resolve("inbox"))) {

            for (Path path : files) {
                if (!Files.isRegularFile(
                        path, LinkOption.NOFOLLOW_LINKS)
                        || !Dpd1FileName.isValid(path.getFileName().toString())) {
                    continue;
                }

                try {
                    register(path);
                    if (System.currentTimeMillis() - Files.getLastModifiedTime(path).toMillis() < quietMs) continue;
                    process(path);
                } catch (Exception e) {
                    metrics.pollError();

                    log.atError()
                            .addKeyValue("event", "file_deferred")
                            .addKeyValue(
                                    "error_type",
                                    e.getClass().getSimpleName())
                            .log("DPD1 processing deferred");
                }
            }
        } catch (IOException e) {
            metrics.pollError();

            log.atError()
                    .addKeyValue("event", "scan_failed")
                    .addKeyValue(
                            "error_type",
                            e.getClass().getSimpleName())
                    .log("Cannot scan inbox");
        }
    }

    private void register(Path path) throws IOException {
        String name = path.getFileName().toString();
        if (name.length() > 64) throw new IOException("Filename exceeds supported 64 characters");
        jdbc.update("INSERT INTO file_status(reference_no,file_name,file_size) "
                + "VALUES(1,?,?) ON DUPLICATE KEY UPDATE id=file_status.id",
                name, Files.size(path));
        jdbc.update("UPDATE file_status SET ingest_order=id WHERE reference_no=1 AND file_name=? AND ingest_order IS NULL",name);
    }

    private void process(Path path) throws Exception {
        BasicFileAttributes before = Files.readAttributes(
                path, BasicFileAttributes.class);

        if (System.currentTimeMillis()
                - before.lastModifiedTime().toMillis() < quietMs) {
            return;
        }

        // The filename is the stable identity; the hash protects checkpoint reuse.
        String id = path.getFileName().toString();

        if (id.length() > 64) {
            throw new IOException(
                    "Filename exceeds supported 64 characters");
        }

        try (Connection lock = dataSource.getConnection()) {
            if (!claim(lock, id)) {
                return;
            }

            Path snapshot = null;

            try {
                // Keep temporary snapshots outside the DPD1 inbox/processed root.
                Path snapshots = root.resolveSibling(".work").resolve("dpd1");
                Files.createDirectories(snapshots);

                snapshot = Files.createTempFile(
                        snapshots, "input-", ".tmp");

                Files.copy(
                        path,
                        snapshot,
                        StandardCopyOption.REPLACE_EXISTING);

                BasicFileAttributes after = Files.readAttributes(
                        path, BasicFileAttributes.class);

                if (before.size() != after.size()
                        || !before.lastModifiedTime().equals(
                        after.lastModifiedTime())
                        || Files.mismatch(path, snapshot) != -1) {
                    return;
                }

                com.example.dpd1.logs.LogArchive.checkConflict(path,root.resolve("processed"));
                String owner = UUID.randomUUID().toString();
                String fingerprint = com.example.dpd1.status.FileFingerprint.sha256(snapshot);
                long[] resume = {0L,0L};

                // Rebuild this file's accounts so corrected content cannot
                // leave removed BOIDs or obsolete fields behind.
                // The file row and its attempt history remain unchanged.
                new org.springframework.transaction.support.TransactionTemplate(
                        new org.springframework.jdbc.datasource
                                .DataSourceTransactionManager(dataSource))
                        .executeWithoutResult(transaction -> {
                            Map<String,Object> previous = jdbc.queryForMap(
                                    "SELECT file_name,content_sha256,checkpoint_offset,next_batch FROM file_status "
                                            + "WHERE reference_no=1 AND file_name=? FOR UPDATE",
                                    id);

                            boolean same = fingerprint.equals(previous.get("content_sha256"));
                            if (same) {
                                resume[0] = ((Number)previous.get("checkpoint_offset")).longValue();
                                resume[1] = ((Number)previous.get("next_batch")).longValue();
                            } else {
                            if(previous.get("content_sha256")!=null) log.info("Changed DPD1 file version; resetting checkpoint; file={}",id);
                            jdbc.update(
                                    "DELETE af "
                                            + "FROM dpd1_account_file af "
                                            + "JOIN dpd1_account a "
                                            + "ON a.id=af.account_id "
                                            + "WHERE a.file_name=?",
                                    id);

                            jdbc.update(
                                    "DELETE FROM dpd1_account "
                                            + "WHERE file_name=?",
                                    id);

                            jdbc.update(
                                    "DELETE FROM dpd1_batch "
                                            + "WHERE file_name=?",
                                    id);

                            jdbc.update(
                                    "DELETE FROM dpd1_batch_failure "
                                            + "WHERE file_name=?",
                                    id);

                            jdbc.update(
                                    "DELETE FROM dpd1_reject "
                                            + "WHERE file_name=?",
                                    id);

                            }
                            jdbc.update(
                                    "UPDATE file_status SET "
                                            + "status='RUNNING',"
                                            + "attempts=LEAST("
                                            + "COALESCE(attempts,0)+1,"
                                            + "2147483647),"
                                            + "ingest_order=COALESCE(ingest_order,id),"
                                            + "total_records=NULL,processed_records=NULL,"
                                            + "owner_token=?,"
                                            + "last_error=NULL,"
                                            + "checkpoint_offset=?,"
                                            + "next_batch=?,"
                                            + "content_sha256=?,"
                                            + "file_size=? "
                                            + "WHERE reference_no=1 AND file_name=?",
                                    owner, resume[0], resume[1], fingerprint, after.size(), id);
                        });

                long runStarted = System.nanoTime();

                try {
                    runBatches(snapshot, id, owner, resume[0], resume[1]);

                    ensureLock(lock, id);

                    if (Files.mismatch(path, snapshot) != -1) {
                        throw new IOException(
                                "Input changed during processing");
                    }

                    long checkpoint = jdbc.queryForObject(
                            "SELECT checkpoint_offset FROM file_status "
                                    + "WHERE reference_no=1 AND file_name=?",
                            Long.class, id);

                    if (checkpoint != Files.size(snapshot)) {
                        throw new IOException(
                                "Not all bytes checkpointed");
                    }

                    long rejects = jdbc.queryForObject(
                            "SELECT COUNT(*) FROM dpd1_reject "
                                    + "WHERE file_name=?",
                            Long.class, id);

                    if (rejects > 0) {
                        throw new IOException(
                                "Rejected blocks remain; retry scheduled");
                    }

                    long total = jdbc.queryForObject(
                            "SELECT COUNT(*) FROM dpd1_account WHERE file_name=?", Long.class, id);
                    // The IMPORTED transition runs the BOID synchronization trigger
                    // inside this database statement, before the source is archived.
                    if (jdbc.update(
                            "UPDATE file_status "
                                    + "SET status='IMPORTED',total_records=?,processed_records=?,last_error=NULL "
                                    + "WHERE reference_no=1 AND file_name=? AND owner_token=?",
                            total, total, id, owner) != 1) {
                        throw new IllegalStateException(
                                "File ownership changed");
                    }

                    archive(path, id, true);
                    if (jdbc.update("UPDATE file_status SET status='COMPLETED',owner_token=NULL "
                            + "WHERE reference_no=1 AND file_name=? AND owner_token=? AND status='IMPORTED'",
                            id, owner) != 1) {
                        throw new IllegalStateException("Archive completed but status update lost ownership");
                    }
                    metrics.fileResult("completed", runStarted);

                } catch (Exception e) {
                    ensureLock(lock, id);

                    if (!Files.exists(path)) {
                        // The file may already have been archived. Do not falsely
                        // claim it is waiting in the inbox; leave IMPORTED for reconciliation.
                        throw e;
                    }
                    jdbc.update(
                            "UPDATE file_status "
                                    + "SET status='RETRY',last_error=?,owner_token=NULL "
                                    + "WHERE reference_no=1 AND file_name=? AND owner_token=?",
                            e.getClass().getSimpleName(),
                            id,
                            owner);

                    metrics.fileResult("retry", runStarted);

                    log.atWarn()
                            .addKeyValue("event", "file_attempt_failed")
                            .addKeyValue("file_name", id)
                            .addKeyValue(
                                    "error_type",
                                    e.getClass().getSimpleName())
                            .log("File stays in inbox for retry");
                }

            } catch (Exception error) {
                // Failures during snapshot creation or transaction setup also
                // leave the input in the inbox. Do not change an archived file.
                if (Files.exists(path)) {
                    try {
                        ensureLock(lock, id);
                        jdbc.update("UPDATE file_status SET status='RETRY',last_error=?,owner_token=NULL "
                                        + "WHERE reference_no=1 AND file_name=?",
                                error.getClass().getSimpleName(), id);
                    } catch (Exception statusError) {
                        error.addSuppressed(statusError);
                    }
                }
                throw error;
            } finally {
                try {
                    if (snapshot != null) {
                        Files.deleteIfExists(snapshot);
                    }
                } finally {
                    release(lock, id);
                }
            }
        }
    }

    private void runBatches(
            Path path,
            String id,
            String owner,
            long offset,
            long batchNo) throws Exception {

        ThreadPoolExecutor workers = new ThreadPoolExecutor(
                4,
                4,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(4),
                (task, pool) -> {
                    if (pool.isShutdown()) {
                        throw new RejectedExecutionException(
                                "Batch executor stopped");
                    }

                    metrics.callerRuns();
                    task.run();
                });

        metrics.bind(workers);

        AtomicReference<Exception> failure = new AtomicReference<>();

        try (Dpd1Reader reader =
                     new Dpd1Reader(path, offset, charset)) {

            List<Dpd1Reader.Record> batch = new ArrayList<>(1000);
            long bytes = 0;

            while (failure.get() == null) {
                long resume = reader.nextOffset();
                Dpd1Reader.Record record = null;

                for (int attempt = 1;
                     attempt <= streamAttempts;
                     attempt++) {

                    try {
                        record = reader.next();
                        break;
                    } catch (IOException ex) {
                        if (attempt == streamAttempts) {
                            throw ex;
                        }

                        metrics.retryStream();
                        backoff(attempt);
                        reader.reopen(resume);
                    }
                }

                if (record == null) {
                    break;
                }

                batch.add(record);
                bytes += record.end - record.start;

                if (batch.size() >= 1000
                        || bytes >= 8L * 1024 * 1024) {

                    submit(
                            workers,
                            failure,
                            id,
                            owner,
                            batchNo++,
                            batch);

                    batch = new ArrayList<>(1000);
                    bytes = 0;
                }
            }

            if (failure.get() == null && !batch.isEmpty()) {
                submit(
                        workers,
                        failure,
                        id,
                        owner,
                        batchNo,
                        batch);
            }

        } catch (Exception e) {
            failure.compareAndSet(null, e);

        } finally {
            workers.shutdown();

            // Wait until workers can no longer commit.
            boolean interrupted = false;

            for (;;) {
                try {
                    if (workers.awaitTermination(
                            1, TimeUnit.SECONDS)) {
                        break;
                    }
                } catch (InterruptedException e) {
                    interrupted = true;
                    failure.compareAndSet(null, e);
                }
            }

            if (interrupted) {
                Thread.currentThread().interrupt();
            }

            metrics.unbind(workers);
        }

        if (failure.get() != null) {
            throw failure.get();
        }
    }

    private void submit(
            ThreadPoolExecutor workers,
            AtomicReference<Exception> failure,
            String id,
            String owner,
            long number,
            List<Dpd1Reader.Record> batch) {

        workers.execute(() -> {
            if (failure.get() != null) {
                return;
            }

            long started = System.nanoTime();

            for (int attempt = 1;
                 attempt <= batchAttempts;
                 attempt++) {

                try {
                    store.write(id, owner, number, batch);
                    metrics.batchResult("committed", started, batch);

                    log.atInfo()
                            .addKeyValue("event", "batch_committed")
                            .addKeyValue("file_name", id)
                            .addKeyValue("batch_no", number)
                            .addKeyValue("blocks", batch.size())
                            .addKeyValue(
                                    "duration_ms",
                                    TimeUnit.NANOSECONDS.toMillis(
                                            System.nanoTime() - started))
                            .log("DPD1 batch committed");

                    return;

                } catch (Exception e) {
                    if (attempt == batchAttempts) {
                        metrics.batchResult("failed", started, batch);
                        failure.compareAndSet(null, e);

                        try {
                            jdbc.update(
                                    "INSERT INTO dpd1_batch_failure"
                                            + "(file_name,batch_no,"
                                            + "start_offset,end_offset,"
                                            + "error_type) "
                                            + "SELECT ?,?,?,?,? "
                                            + "FROM file_status "
                                            + "WHERE reference_no=1 AND file_name=? "
                                            + "AND owner_token=? "
                                            + "ON DUPLICATE KEY UPDATE "
                                            + "error_type=VALUES(error_type)",
                                    id,
                                    number,
                                    batch.get(0).start,
                                    batch.get(batch.size() - 1).end,
                                    e.getClass().getSimpleName(),
                                    id,
                                    owner);

                        } catch (Exception unavailable) {
                            log.warn(
                                    "Batch {} diagnostics unavailable; "
                                            + "checkpoint allows replay",
                                    number);
                        }

                        return;
                    }

                    metrics.retryBatch();

                    try {
                        backoff(attempt);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        failure.compareAndSet(null, interrupted);
                        return;
                    }
                }
            }
        });
    }

    private static void backoff(int attempt)
            throws InterruptedException {

        Thread.sleep(
                Math.min(
                        8000L,
                        500L * (1L << Math.min(attempt, 4))));
    }

    private static boolean claim(Connection connection, String id)
            throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement("SELECT GET_LOCK(?,0)")) {

            statement.setString(1, id);

            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getInt(1) == 1;
            }
        }
    }

    private static void ensureLock(Connection connection, String id)
            throws SQLException {

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT IS_USED_LOCK(?)=CONNECTION_ID()")) {

            statement.setString(1, id);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next() || !result.getBoolean(1)) {
                    throw new SQLException("Lost file claim");
                }
            }
        }
    }

    private static void release(Connection connection, String id) {
        try (PreparedStatement statement =
                     connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {

            statement.setString(1, id);
            statement.execute();

        } catch (SQLException e) {
            log.warn(
                    "Claim connection closed; "
                            + "server releases session lock");
        }
    }

    private void archive(
            Path source,
            String id,
            boolean success) throws IOException {

        if (!success) {
            return;
        }

        Path directory = root.resolve("processed");
        Files.createDirectories(directory);

        Path archived = com.example.dpd1.logs.LogArchive.movePreservingVersions(source,directory);

        log.atInfo()
                .addKeyValue("event", "file_archived")
                .addKeyValue("file_name", id)
                .addKeyValue("destination", "processed")
                .addKeyValue("archive_name", archived.getFileName().toString())
                .log("DPD1 file archived");
    }
}