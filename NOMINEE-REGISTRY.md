# Nominee registry importer (existing DPD1/Fyers/Upstox application)

This project uses the previously supplied file-registry-v2 source plus the latest Fyers 8/16-digit DpCode fix and bank-compatible Upstox reader. The three existing importers and Maven dependencies remain intact. The nominee module reads the supplied single-sheet XLSX format with Java's standard ZIP/XML APIs. Java 25 remains the Maven target.

## Installation on the existing database

1. Stop the application and any database backfill. Back up the database. This module requires the already installed `file_registry` (including `reference_no`, `total_records`, and hidden source keys), `file_data_records`, physical `file_data` (BOID primary key), and the existing `file_data_registry_bi` / `boid_detail_ai` triggers and `boid_put_record` procedure from the one-row-per-BOID setup. The `file_data` registry-ID removal migration should already be applied. Do NOT rerun the earlier registry/BOID installation scripts on your live database.
2. Run only `add-nominee-registry.sql` in MySQL Workbench as an administrator. This creates the new file metadata table; no existing tables are altered. The application database account must be able to insert into `nominee_registry_file`, `file_registry`, and `file_data_records`, read the existing tables, and see the prerequisite trigger metadata (MySQL TRIGGER privilege). The existing triggers execute under their configured definers.
3. If merging into your local project, copy the three Java files from `src/main/java/com/example/dpd1/nominee/` and append the new `nominee:` block to your current `application.yml` (do not duplicate the block). The patch ZIP includes a configuration snippet for this purpose.
4. In PowerShell from the project root, use your usual working database/DPD1/Upstox environment settings. Add:

```powershell
$env:NOMINEE_ENABLED = 'true'
$env:NOMINEE_ROOT = 'C:\nominee-data'
mvn -version
mvn clean package -DskipTests
java -jar target/dpd1-importer-1.0.0.jar
```

Maven must report JDK 25. No additional dependencies or separate application are required.
5. The app creates `C:\nominee-data\inbox` and `C:\nominee-data\processed`. Publish the workbook in inbox by copying with a temporary extension, then renaming to `.xlsx` once complete. Close Excel and do not modify the published file. The poll interval is 60 seconds and quiet period 10 seconds. Successfully processed files are archived as `processed/<SHA-256>/<filename>`; failures stay in inbox and are retried. A committed identical file is not reinserted and is archived again if needed. The workbook is not bundled.

## Extracted fields

| Workbook header | JSON key |
|---|---|
| Boid | boid |
| Name of Nominee | nomineeName |
| Minor D.O.B. | dob |
| Nom. RelationShip Desc | relationship |

The workbook contains DOBs for adults too, so the importer preserves all populated DOB cells (ISO yyyy-MM-dd) and stores missing DOB as JSON null. It does not infer age or filter records. Relationship uses the descriptive label, not the numeric code. Name and relationship text are preserved as stored in the workbook. BOID is a string; numeric Excel BOIDs are rejected because Excel may round 16-digit identifiers. Source row numbers distinguish multiple nominees, including repeats. No UCC or old/new values are present in the four extracted fields; those are not invented. Existing UCC and DPD1/LOG data are preserved by the BOID procedure. Old/new nominee entries contain JSON null in their existing record wrappers.

The supported format is a single-sheet .xlsx workbook with these exact headers (case-insensitive, surrounding spaces ignored), header in the first nonempty row, text BOIDs of 16 digits, and valid names and relationship descriptions. Excel integer date serials (1900/1904 date systems) and ISO / day-month-year slash text dates are supported. Multi-sheet, encrypted, formula-based, opt-out rows missing name/relationship, .xls and other layouts are not supported; invalid input is retained, not silently skipped. Bounds: 100,000 worksheet rows and 128 MiB per XML part; the workbook is loaded in memory.

## Data flow

`NomineeRegistryImporter` -> `NomineeRegistryReader` -> `NomineeRegistryStore` -> `nominee_registry_file` -> `file_registry` (type NOMINEE_REGISTRY, reference 3, count of source rows, file_date NULL because the workbook is not dated at file level) -> `file_data_records` -> existing BOID triggers -> `file_data.nominee_registry`. The main table does not receive new file_registry_ids metadata. Source IDs remain internal in the detail table for integrity. Each file is saved in a single transaction; failed imports roll back and remain in inbox. Existing BOID rows are updated, new ones inserted. Each source row is a separate nominee history entry. No view is created and no old/new changes are inferred. Repeated file snapshots with different content are retained as history rather than overwriting previous snapshots. As with the existing Upstox module, the whole-file transaction and shared scheduling thread may delay other polling; large files may need tuning or batching later.

## Verify

```sql
USE dpd1;
SELECT id, reference_no, file_name, total_records, created_at
FROM file_registry WHERE reference_no=3 ORDER BY id DESC;

SELECT boid, reference_no, nominee_registry
FROM file_data WHERE nominee_registry IS NOT NULL LIMIT 20;

SELECT boid, reference_no, dpd1, `log`, nominee_registry
FROM file_data WHERE nominee_registry IS NOT NULL
AND (dpd1 IS NOT NULL OR `log` IS NOT NULL) LIMIT 20;

SELECT r.id,r.file_name,r.total_records,COUNT(d.id) AS stored_rows,
       COUNT(DISTINCT d.boid) AS distinct_boids
FROM file_registry r LEFT JOIN file_data_records d ON d.file_registry_id=r.id
WHERE r.reference_no=3 GROUP BY r.id,r.file_name,r.total_records;
```

For the supplied workbook, expected file-level counts: 7,837 source rows and 7,005 distinct BOIDs, including 707 BOIDs with multiple entries and one missing DOB. Overall `file_data` count increases only for BOIDs not already present. Do not expect all 7,005 to be new.

## Validation

All 12 production Java classes compiled together using JDK 21 and the dependencies from the supplied Spring Boot JAR. A direct Java execution parsed all 7,837 workbook rows; independent XML extraction verified all four field values row by row, including the converted dates and blank DOB. Full Maven Java 25 build and live MySQL transaction, trigger, archive and retry integration were not tested here. Existing tests are retained. No customer workbook, extracted personal records, database credentials or built JAR are included.
