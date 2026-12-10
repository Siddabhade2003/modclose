# ModClose — retire Nominee and DDPI metadata tables

Target: existing ModClose project, MySQL 8.0 database `secmark-modclose`, after Upstox direct-storage and same-filename replacement patches. Merge ONLY the three Java files included in `src`. The latest DPD1 filename parsing and archive version patch, application.yml timeout settings, readers, pollers and other importers are not replaced.

## What changes

* `FileVersionStore` now resolves Upstox, Nominee and DDPI metadata directly in `file_registry`. It retains existing source IDs and registry IDs, uses the original stable filename-derived source ID for new files, and updates counts only in `file_registry`. The source labels `nominee_registry_file`, `ddpi_registry_file` and `upstox_log_file` remain data values, not SQL table names. Fyers ownership checks are unchanged. The existing common importer advisory lock in `FileStatusStore` must remain in place; do not run uncoordinated external registry writers.
* `NomineeRegistryStore` and `DdpiRegistryStore` no longer require their old metadata tables in schema checks. Extracted JSON, record keys, batch checkpoints, per-file replacement and BOID detail triggers are unchanged.
* Reference numbers 3 and 4 and all existing common records remain unchanged. No new persistent tables, triggers, columns or views. Nominee/DDPI archive behavior remains unchanged; the earlier DPD1-only archive versioning remains intact.

## Installation

1. Stop ALL application instances and other writers (including UI/backend writes, scheduled SQL jobs and external integrations). Check Java processes and wait for shutdown to complete. Back up existing Java files and take a full verified MySQL backup including schema, data, routines, triggers and events. Test on a restored database first. Check separate backend/reporting code and cross-schema objects for old table references; the SQL checks cannot discover all external/dynamic SQL consumers.
2. Extract this patch. Merge `src` into your existing project, overwriting only the three Java files. Do not run old `add-nominee-registry.sql`, `add-ddpi-registry.sql`, or old migration scripts after retirement.
3. From project root run `mvn clean package -DskipTests`. Do not start the JAR until retirement succeeds. If Maven fails because the JAR is locked, check that the ModClose process has fully exited.
4. In MySQL Workbench, execute `01-check-registry-retirement.sql`. It creates a temporary verification procedure and calls it in read-only data-check mode. Expected result `VERIFIED`, with file and record counts. If any SQL error appears, STOP. Do not force DROP or start the updated application against an inconsistent state. Run `04-diagnose-registry-retirement.sql` and inspect results. The gate deliberately rejects missing/incomplete statuses or count mismatches, including historical entries not fully backfilled. It also conservatively rejects even logical-label references in other database objects until reviewed. Use an account able to see all routine definitions and metadata.
5. After a successful dry run and backup, execute `02-retire-registry-tables.sql` while writers are still stopped. It rechecks the same conditions and drops both legacy InnoDB tables together. Expected result `RETIRED`. MySQL DDL implicitly commits; a backup is necessary for recovery. After success, execute `DROP PROCEDURE modclose_retire_registries;` separately.
6. Execute `03-verify-direct-storage.sql`. The first query must return zero legacy tables. Verify all prior registry IDs and counts against your pre-migration results. Start `java -jar target/modclose-1.0.0.jar`.
7. Test a new Nominee workbook and a new DDPI workbook, then a changed file with the same filename for each. Verify status COMPLETED, record counts, unchanged registry IDs for replacements, and BOID JSON. Test Upstox and Fyers imports as regression checks. Check existing DPD1 parsing and archived versions are unaffected. If a problem occurs, retain inputs; do not manually reset checkpoints or disable triggers.

## Recovery

Before DROP, restore original Java files if abandoning the migration. After DROP, restoring only the old Java files is not sufficient: the old code requires the metadata tables. Restore the coordinated database and code backup or plan a reconciliation if any newer imports have occurred; do not blindly restore a stale database over newer data.

## Validation and limits

Based on the supplied Dec 3 MySQL 8.0.46 schema dump (`Pasted text(20261203-063456).txt`), same-filename replacement patch, Upstox direct-storage patch, and reconstructed latest DPD1 archive-patched project. All 26 production Java source files compile with JDK 21 and the available dependency JARs. No live MySQL instance, Java 25 runtime, or Windows filesystem test is available here. SQL verification and real file-import regression tests must be executed in your environment. The retirement script compares existing metadata, per-file counts and each consolidated JSON contribution; because the old tables store metadata only, this is not an independent reparse of the original Excel files. The separate DPD1 finalization timeout is outside this patch.
