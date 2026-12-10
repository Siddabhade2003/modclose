# Shared client log inbox

Based on `dpd1-complete-fyers-separated.zip`. All five existing modules remain in the same Maven project. Fyers and Upstox use their existing readers/stores and existing database schema. No new SQL migration is required for this change. Do not rerun historical migrations.

## Folder configuration (PowerShell)

Stop the old application first. Back up the local project and merge the patch, or extract the complete project to a separate directory. The old `Dpd1LogPoller.java` must not be present; `CommonLogPoller` is the only scheduled client log scanner. If applying the patch, preserve any customized non-log application.yml settings while applying the included log settings.

```powershell
$env:DPD1_ROOT = 'C:\dpd1-data'
$env:LOG_ROOT = 'C:\log-data'
$env:UPSTOX_ENABLED = 'true'
$env:NOMINEE_ENABLED = 'true'
$env:NOMINEE_ROOT = 'C:\nominee-data'
$env:DDPI_ENABLED = 'true'
$env:DDPI_ROOT = 'C:\ddpi-data'
New-Item -ItemType Directory -Force 'C:\log-data\inbox','C:\log-data\processed' | Out-Null
mvn clean package -DskipTests
java -jar target/dpd1-importer-1.0.0.jar
```

Keep your existing DB_URL, DB_USER and DB_PASSWORD settings. Java 25 remains required by the POM. `UPSTOX_ROOT` is no longer read; the old Fyers `dpd1.log-poll-ms` and Upstox poll settings are replaced by `LOG_POLL_MS` (default 60000) and `LOG_QUIET_MS` (default 10000). The Fyers charset remains `dpd1.log-charset` (UTF-8 by default).

## Routing and archiving

- One scheduled poller scans regular `.csv` files in the common inbox. Copy inputs using a temporary extension then publish by rename; never edit a published file. Run one application instance for this shared folder.
- Fyers: case-insensitive `client_id`, `dpcode`, `created_at` headers. Its existing reader validates the supported modification-specific layout and rows.
- Upstox: exact `data`, `requestid`, `ucc` headers as in the supplied sample logs. Its existing reader validates JSON. Other Upstox layouts without these outer headers are not automatically routed; they remain in inbox for review.
- Unknown/ambiguous CSV layouts, duplicate headers, disabled Upstox, and processing failures remain in inbox. New clients need a reader and router rule.
- Success uses the original basename plus `-processed` before the extension in the shared processed folder. No hash or client subfolders. Temporary snapshots are created directly under the log root, outside inbox, and normally deleted after use.
- An existing archive with different content blocks import before database writes, rather than overwriting. Identical archive content can be removed from inbox after the existing store handles it. Fyers still uses filename-based transactional replacement; Upstox still uses SHA-256/request IDs for deduplication. Original database filenames are unchanged. If different clients supply identical filenames, resolve the conflict manually before publishing the second file; consider unique source filenames upstream. Upstox modtype detection still depends on the original filename.
- Move only pending CSV files from the old Fyers and Upstox inboxes into the new inbox. Move already processed files to the new processed folder, never back to inbox; flatten previous hash subfolders if needed, preserve `-processed` names, do not overwrite conflicts. No automatic migration or deletion of old folders is performed. Remove old empty directories only after checking them.

## Verification

```powershell
tree C:\log-data /F /A
```

```sql
SELECT file_name, reference_no, total_records
FROM file_registry WHERE reference_no = 2 ORDER BY id DESC;
```

## Tested here

- All 22 production Java classes compiled with JDK 21 using the original application's bundled dependencies. POM remains Java 25.
- Fyers income log: routed correctly, 4,641 rows parsed.
- Upstox mobile: 1,363 rows; bank: 8,348 rows; nominee addition: 1,293 rows. All routed correctly and parsed by existing readers.
- Standalone smoke test: BOM, ambiguous and duplicate headers, flat archiving, identical duplicate archive handling, and differing-content archive conflict protection passed.
- JUnit tests added; full Maven/JDK 25 build, JUnit suite, live Spring Boot startup, and MySQL integration not run here.
- No customer files or extracted customer records are packaged.
