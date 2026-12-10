# PDF parser structure — local runner inside BlobTriggerFunction

- `BlobTriggerFunction.java`: AWS trigger, PDF orchestration, local public API, original main/msain methods, recursive PDF search, local file/folder constants and debug settings. The dormant HTTP post call remains disabled.
- `PdfFieldSanitizer.java`: unchanged raw field filtering, date and address cleanup, Nuvama corrections.
- `PdfJsonNormalizer.java`: unchanged grouped output and broker-specific rules.
- `LocalPdfRunner.java`: removed; its original code is now inside BlobTriggerFunction.

No changes to the scheduler, database store, XML templates, tests, dependencies or schema. The original Windows paths and folder-context behavior are preserved.

## Install into an existing project
1. Stop the running jar.
2. Extract the source patch into the directory containing pom.xml, replacing files. It includes all three parser classes.
3. Delete the old `src/main/java/com/secmark/scrapper/LocalPdfRunner.java` if it exists. It is no longer used, and parsePdf is private again.
4. Keep your database settings and existing inbox/processed folders.
5. Run `mvn clean package` with Java 25, then `java -jar target/modclose-1.0.0.jar`.

For standalone testing, edit `LOCAL_MODIFICATION_FOLDER`, `LOCAL_MODIFICATION_FILE` and `RUN_SINGLE_FILE` inside BlobTriggerFunction.java and run its main() in the IDE. The local runner does not save to MySQL.

## Verification
All main Java sources compiled using JDK 21 and libraries from the supplied builds. 11 synthetic smoke checks passed. All 26 JSON comparison outputs matched the prior separated-parser version exactly. The Windows local file path, full Java 25 Maven build, and live MySQL integration were not executed here.
