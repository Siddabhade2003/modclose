# PDF parser regression fix

Use this version as a consistent source tree. The previous updated archive already contained a corrected PdfParserStore and PdfScrapper; copying only the test or BlobTriggerFunction leaves incompatible older production files in place.

- BlobTriggerFunction: explicitly normalizes photo status to NOT_CHECKED when external checks are disabled, even if raw extraction returns Failed.
- PdfScrapper: retains NOT_CHECKED initial status and external API guard.
- PdfParserStore: retains filtering for non-common fields marked isModified=true.
- PdfParserImporter: retains detailed parsing and checkpoint replay logic.
- Integration and normalization tests verify the required behavior; no failing tests are disabled.

For existing projects use the patch archive, extracting its `src` folder into the folder containing pom.xml and replacing all included files. Stop the running application before building. Keep your existing modclose data directory and database settings. No schema changes are needed relative to the previous PDF merge.

PowerShell: `mvn clean test` then `mvn clean package` and `java -jar target/modclose-1.0.0.jar` after a successful build.

Validation: all main sources compiled with JDK 21 and dependencies extracted from the supplied original jars. A standalone Java regression harness passed the two reported assertion scenarios, a legacy photo Failed input with external checks disabled, and unknown-template rejection. Maven and Java 25 are unavailable in this environment; full Maven tests and MySQL integration have not been run here.
