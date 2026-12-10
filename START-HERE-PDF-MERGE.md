# DPD1 Audit Log + PDF Parser

This is a single Spring Boot Maven source project, based on the uploaded DPD1 application. Java 25 and Spring Boot 4.1.2 are unchanged. The original parser's Java packages, XML templates and JSON mappings are included. One Spring Boot entry point starts the existing importers and the new PDF scheduler. No separate AWS Lambda is required for local PDF ingestion.

## Run on Windows PowerShell

1. Stop the existing application (Ctrl+C in its terminal) and extract this ZIP to a new directory. Keep the original project, working directories and database backup. Do not run both versions against the same inbox.
2. Open PowerShell in `dpd1-audit-log-source` (the directory containing `pom.xml`). Confirm `java -version` and `mvn -version` both report Java 25. If Maven reports an older JDK, set `JAVA_HOME` to your installed JDK 25 folder and prepend its `bin` to `PATH` in this session.
3. Configure the existing MySQL connection. The uploaded application uses `secmark-modclose` by default, not `dpd1`.

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/secmark-modclose?useUnicode=true&characterEncoding=UTF-8&serverTimezone=UTC&connectTimeout=10000&socketTimeout=660000'
$env:DB_USER = 'root'
$env:DB_PASSWORD = Read-Host 'MySQL password'
# Optional: point at the original modclose working folder to preserve your input/archive locations.
# $env:APP_STORAGE_ROOT = 'C:/path/to/original/dpd1-audit-log-source/modclose'
mvn clean package
java -jar target/modclose-1.0.0.jar
```

The DB must already have the existing DPD1 application's schema and migrations. For an existing installation do not re-import `modclose-db-schema.sql` (it contains destructive DROP statements). The new `pdf_parser_result` table is created by the existing startup SQL initialization. If startup schema creation is not permitted, have the DBA run only `add-pdf-parser.sql` in your existing database. Keep all current database triggers and procedures unchanged.

4. Copy complete PDFs into `modclose/pdf/inbox` (or `APP_STORAGE_ROOT/pdf/inbox`). Publish them by copying to a temporary extension and renaming to `.pdf` after the copy finishes. No recursive scan. Keep original filenames unique across clients. File identity is original filename; a changed version of the same filename updates its result. Previous physical PDFs are preserved with `-processed-v2`, etc. The scheduler polls every 60 seconds by default; files must be quiet for at least 10 seconds. A 50 MiB default per-file size limit can be changed with `PDF_MAX_BYTES`. Set `PDF_ENABLED=false` to disable this importer, or `PDF_POLL_MS` to adjust polling.

## Workflow

`PDF inbox -> file_status READY -> RUNNING -> snapshot -> original template selection and parsing -> normalize fields -> MySQL + checkpoint -> IMPORTED -> processed archive -> COMPLETED`

Unsupported, invalid or failed PDFs remain in inbox for retry. `IMPORTED` means database writes succeeded but archive/final status may still be pending. If a crash occurs after the move and before COMPLETED, verify the archived PDF's SHA-256 and the committed database result before manually reconciling status, following the existing application's recovery approach. `COMPLETED` means extraction/storage completed, not that every required field was present or verified. Total records is one per PDF document, not number of extracted attributes.

Existing source references remain 1 = DPD1, 2 = log, 3 = nominee registry, 4 = DDPI registry. PDF uses new `file_status.reference_no = 5`. `pdf_parser_result` is intentionally separate from `file_data`, `file_data_records`, and `file_registry`: their existing triggers only support references 1–4, and some PDF forms lack a reliable BOID. No identifiers are invented; UCC/BOID are extracted when available. `pdf` contains normalized fields only; raw parser fields remain internal for identifier extraction. `pdf_old_value` / `pdf_new_value` arrays contain non-common fields with confirmed different, non-null old and new values, preserving group/name/value. One-sided values remain in `pdf` but are not treated as confirmed changes. Use those fields for a future matching scheduler. No automatic BOID matching or frontend changes were added.

```sql
SELECT file_name, status, total_records, attempts, last_error, updated_at
FROM file_status WHERE reference_no=5 ORDER BY updated_at DESC;

SELECT file_name, boid, ucc, template_name, modification_type,
       pdf, pdf_old_value, pdf_new_value, updated_at
FROM pdf_parser_result ORDER BY updated_at DESC;
```

The original templates cover Nuvama, Upstox, Fyers, Bajaj and PhonePe; actual coverage depends on their marker and extraction rules. The flat inbox does not preserve the source folder names that the old manual parser used to infer some modification types. Upstox modification forms infer bank, mobile, email and address types from extracted new/changed values first, after removing ambiguous mobile values that duplicate explicitly labelled bank accounts. Multiple independent changes are preserved. Original folder and filename suffix rules are retained as fallbacks and for other brokers. Ambiguous files may retain a generic modification type. The XML coordinates are unchanged pending real-PDF validation. No changes were made to the extraction rules themselves except the Nuvama XML resource filename case fix. The original parser guides are retained for reference, but this document supersedes their local run instructions.

## External services and validation

The scheduler invokes the local parser route (no legacy duplicate-check API or AWS S3 trigger). External OCR/photo/signature API calls are disabled by default to avoid transferring customer PDFs to remote services. They can be enabled only deliberately with `-Dparser.external.enabled=true` before `-jar`, after reviewing endpoints, credentials, authorization and network policy. Scanned PDFs and fields that require external OCR may not extract; failed or missing verification values must not be treated as confirmed matches. The inherited parser has older PDF/crypto dependencies and should be reviewed for security and licensing before production use.

Validation here: all main Java source files compiled using JDK 21 against libraries extracted from the two supplied JARs; a generated Upstox sample matched its template and extracted a synthetic holder name; an unknown template was rejected. The exact Java 25 Maven build, newly declared Maven dependency versions, database writes, and real client PDF extraction could not be tested in this environment (Maven/JDK 25/MySQL and real sample PDFs unavailable). Run `mvn clean package` on the target system; JUnit tests for synthetic extraction, unknown templates and old/new separation are included. This is a source ZIP, not a tested production JAR.

The ZIP excludes previously processed customer files, database data dumps, application logs, old target binaries and backup directories. Your existing data remains in the original project and database.

## Updated parser output (December 9, 2026)

The supplied latest BlobTriggerFunction is the base of this update. Valid CDSL DP ID and client ID (eight digits each) are combined into `boId`; incomplete IDs are not invented. Photo verification is `NOT_CHECKED` when the external service is disabled or the required pages are absent. No schema changes are required.

Previously stored PDFs are not rewritten automatically. To regenerate an old result, copy the original PDF into the PDF inbox using its original filename, not the archive's `-processed` filename. The store now compares existing persisted JSON against the new parser output before reusing a completed checkpoint, so a same-hash replay can update stale JSON. Existing archives remain protected. Back up the database first and stop any older application instance before running the update.

Update validation: JDK 21 compilation of all main sources and 17 direct smoke checks passed using supplied dependency jars, including synthetic bank/mobile/email normalization, clean JSON, BOID joining, changed-value arrays, a generated Upstox PDF and unknown-template rejection. Added four normalization JUnit cases and updated integration tests. The full Java 25 Maven suite, live MySQL replay, and the real bank PDF still require verification on the target system.
