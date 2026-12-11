# DPD1 filenames with day and month

Accepts `08DPD1UX 5 OCT`, `08DPD1UX 05 oct`, `08DPD1UX 5 OCT 2026`, and existing formats `08DPD1UX 5Oct2026` and `08DPD1UX.05102026`.

When no year is supplied, production uses the year of `file_status.created_at` (first registration, as seen by the MySQL session); the offline preview uses the current local calendar year. An explicitly supplied year always wins. For historical files or files from a previous year, use a filename containing the actual year. Original filename remains the database identity: do not reuse the same yearless filename for different years, because a repeated filename is treated as a replacement/retry. Keep the JVM and MySQL calendar/time-zone settings aligned, especially around New Year.

## Installation
1. Stop the application and merge the source patch into the directory containing `pom.xml`.
2. Check whether your database has the DPD1 registry trigger: `SHOW TRIGGERS FROM \`secmark-modclose\` WHERE \`Trigger\` = 'unified_dpd1_registry_ai';`. If this existing trigger writes to `file_registry` as in the supplied schema, back up the database and save its full `SHOW CREATE TRIGGER` output. Test `03-support-dpd1-day-month.sql` against a restored database, then run it once in MySQL Workbench with all writers stopped. If the trigger is absent, do not create it just for this patch; verify your own schema constraints instead. If its definition differs, adapt the migration with your DBA. No table changes are needed. The original `01-support-dpd1-text-date.sql` is historical; use the new migration instead.
3. Build: `mvn clean package`.
4. Offline test: `java -jar target/modclose-1.0.0.jar --local-parse dpd1 "local-test-samples/dpd1/08DPD1UX 5 OCT" --all`.
5. Start normal application: `java -jar target/modclose-1.0.0.jar`. Place the actual file in `modclose/ddp1/inbox`.

For a new import registered in 2026, the registry date is `2026-10-05` and `dpd1_account.file_date` is `20261005`. The original filename is preserved in the DB; successful archive is `08DPD1UX 5 OCT-processed` (version suffix if required). Other importers and PDF parser are untouched.

Full Maven/JDK 25 build and live MySQL trigger execution must be verified locally.
