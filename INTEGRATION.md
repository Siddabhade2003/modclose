# Combined DPD1 / Fyers / Upstox importer

This is the original editable Maven project with an additive Upstox implementation. All original Java source files, tests, SQL scripts and audit flow documentation are retained. The existing pom.xml targets Java 25; use JDK 25 and Maven on your machine. No additional dependency is required. The original data, archived customer CSVs, logs, IDE settings and old compiled artifacts are excluded.

## Run (PowerShell)

From this directory, using the existing MySQL database and credentials:

```powershell
$env:DB_USER = 'dpd1'
$env:DB_PASSWORD = 'your-password'
$env:DPD1_ROOT = 'C:\dpd1-data'
$env:UPSTOX_ENABLED = 'true'
$env:LOG_ROOT = 'C:\log-data'
mvn clean package
java -jar target/dpd1-importer-1.0.0.jar
```

DPD1 input remains in `C:\dpd1-data\inbox`. All client log CSV files go into `C:\log-data\inbox`. The shared scheduler routes them by CSV headers and archives successful files directly in `C:\log-data\processed` with `-processed` before the extension. See `SHARED-LOG-FLOW.md` for current configuration, migration, and validation. Upstox is disabled by default; set `UPSTOX_ENABLED=true` to enable it. Upstox processes a whole file in memory and one transaction, not the DPD1 batch/checkpoint mechanism.

The new tables are `upstox_log_file` and `upstox_modification_log`. Full JSON is preserved; request ID is unique and BOID and UCC are indexed. Identical files are skipped; identical requests across files are not duplicated; a conflicting payload for an existing request ID rolls back the file for operator review. The file record count is the number of input records, not necessarily new requests. Existing Fyers/DPD1 tables are untouched by Upstox. Use a database user with CREATE, SELECT, INSERT and REFERENCES permissions as well as existing importer grants.

```sql
USE dpd1;
SELECT * FROM upstox_log_file;
SELECT request_id, boid, ucc, data->>'$.oldMobile' AS old_mobile,
       data->>'$.newMobile' AS new_mobile FROM upstox_modification_log;
SELECT COUNT(*) FROM upstox_modification_log;
```

## Validation
All combined main Java sources compiled with local JDK 21 against dependencies extracted from the supplied original JAR. Actual Upstox CSV extraction returned 1,363 records and all JSON objects matched a Python CSV/JSON reference parse. Maven is unavailable here and the original pom targets JDK 25, so the full Maven build, original unit tests, application startup and live MySQL writes were not tested. No customer data is bundled.
