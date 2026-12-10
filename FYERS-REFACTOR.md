# Fyers log package refactor

This is a structural change to the existing application, not a new service.

- `fyers/FyersLogReader.java`: existing CSV parsing, layout selection, timestamp conversion, 8/16-digit DpCode validation, and streaming typed audit records.
- `fyers/FyersLogStore.java`: JDBC batch writes of 500 records, transactional replacement by filename, existing named locks, and file status updates.
- `fyers/FyersLogImporter.java`: client-specific snapshot, import, retry, and direct `-processed.csv` archiving. Scheduling is now handled by `logs/CommonLogPoller.java`.
- `Dpd1LogPoller.java` is replaced, not kept as a second scheduled bean. The old test is replaced by `fyers/FyersLogReaderTest.java`.

## Apply the small patch to an existing project

1. Stop the application. Back up your local source.
2. Merge the patch's `src` directory into your existing Maven project root. `ProcessedFiles.java` is the existing shared filename helper (included for convenience).
3. Remove `src/main/java/com/example/dpd1/Dpd1LogPoller.java` and `src/test/java/com/example/dpd1/Dpd1LogPollerTest.java`. Do not leave the old scheduled importer active.
4. Run `mvn clean package -DskipTests` with Java 25, then `java -jar target/dpd1-importer-1.0.0.jar`. Use `mvn test` to run the test suite when the test database is configured as documented in the original project.

The shared log folder update supersedes the original Fyers-only folder configuration. Set `LOG_ROOT=C:\log-data` for the common inbox and processed folder. `DPD1_ROOT` now applies to DPD1 files only. The database continues to use `dpd1_log_file`, `dpd1_audit_log`, and existing registry/data synchronization triggers. Do not rerun historical SQL migrations for this refactor. See `SHARED-LOG-FLOW.md`.

## Complete project archive

The complete archive combines the supplied nominee project, nominee old/new removal patch, processed-filename patch, DDPI integration and this Fyers refactor. DDPI settings are explicitly included in application.yml. The original SQL scripts are retained as historical integration files, not a fresh database installation sequence. Use the small patch if your local project has other modifications not present in the supplied archives. The shared archive now prevents overwriting different content under the same filename. Existing parsing and database transaction boundaries are preserved.

## Validation

All 18 production Java classes compiled with JDK 21 against dependencies from the supplied combined Spring Boot JAR. The reader parsed all 4,641 records in the supplied income log: 4,632 16-digit and 9 8-digit identifiers. A standalone smoke check also tested quoted commas, embedded newlines, escaped quotes and invalid DpCode rejection. The original two CSV reader JUnit tests were relocated to the Fyers package. Full Java 25 Maven build, JUnit execution and live database integration were not run here. No customer CSV or extracted customer records are included.
