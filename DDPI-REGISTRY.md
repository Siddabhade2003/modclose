# DDPI registry integration (existing project only)

1. Stop the Java application and any database backfill jobs; back up MySQL.
2. Run add-ddpi-registry.sql in MySQL Workbench as a database administrator. Execute the whole script (Ctrl+Shift+Enter) with delimiters intact and stop on errors. It expects the physical one-row-per-BOID schema after removal of registry metadata and nominee old/new columns from the main table. Do not run older migrations/backfill procedures after this one (they do not understand reference 4). No existing records are deleted; MySQL DDL is not transactional.
3. Merge src/ into the existing project. ProcessedFiles.java is identical to the earlier archive utility. Do not replace existing importers, application.yml or pom.xml. Configuration uses Spring environment variables, no YAML edit required.
4. In PowerShell in the existing project, keeping its current DB and other module configuration:

    $env:DDPI_ENABLED = 'true'
    $env:DDPI_ROOT = 'C:\ddpi-data'
    mvn clean package -DskipTests
    java -jar target/dpd1-importer-1.0.0.jar

5. Publish DDPI_81800.xls to C:\ddpi-data\inbox after startup. The poller checks every 60 seconds, waits for a 10-second quiet period, imports the workbook in a transaction, verifies all records were materialized, then moves it to processed/DDPI_81800-processed.xls. Same-content duplicates are not reinserted. A conflicting archive filename with different content is retained in inbox rather than overwriting the archive. Publish files atomically; do not edit published files.

DDPI uses reference 4 and one ddpi_registry JSON column in both tables. The four extracted fields are poaType, boid, boAccountName, registrationDate. Registration date is ISO yyyy-MM-dd. file_date stays NULL because the report covers a period, not one business date. Internal registry links and stable detail IDs remain necessary for per-file counting and audit; not embedded in the BOID JSON. Each detail is preserved under its own internal record key. The actual workbook has OOXML content despite .xls extension, one data sheet and one empty sheet. Genuine binary BIFF .xls is not supported by this reader. Maximum 100,000 report rows (plus limited preamble), 128 MiB per XML part. One transaction per workbook; large files can delay the other pollers. No extra dependencies.

Verify:

    SELECT file_name,total_records FROM file_registry WHERE reference_no=4;
    SELECT COUNT(*) AS records,COUNT(DISTINCT boid) AS unique_boids FROM file_data_records WHERE reference_no=4;
    SELECT boid,reference_no,JSON_PRETTY(ddpi_registry) FROM file_data WHERE ddpi_registry IS NOT NULL LIMIT 10;

Expected for the supplied workbook only: 42,336 source records and 10,583 unique BOIDs. Tested Java 21 compilation against existing JAR dependencies; actual workbook extraction verified field-by-field against independent XML extraction. MySQL migration and live integration not executed here, nor the full Java 25 Maven build. No customer workbook or extracted data included in this source patch.
