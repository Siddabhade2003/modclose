# Test import parsing locally without MySQL

From the project root, build normally using JDK 25 and Maven:

```powershell
mvn clean package
```

Do not start the ordinary Spring Boot application for offline testing. The `--local-parse` argument is handled in `Dpd1Application.main()` before calling `SpringApplication.run()`.

## Try the included synthetic files

```powershell
java -jar target/modclose-1.0.0.jar --local-parse dpd1 "local-test-samples/dpd1"
java -jar target/modclose-1.0.0.jar --local-parse logs "local-test-samples/logs"
java -jar target/modclose-1.0.0.jar --local-parse nominee "local-test-samples/nominee"
java -jar target/modclose-1.0.0.jar --local-parse ddpi "local-test-samples/ddpi"
```

The files contain invented example data only. `local-test-samples/bad` intentionally contains one rejected DPD1 block and one valid block to test error reporting (exit code 1).

## Use your files or folders

```powershell
java -jar target/modclose-1.0.0.jar --local-parse dpd1 "modclose/ddp1/inbox"
java -jar target/modclose-1.0.0.jar --local-parse logs "modclose/log/inbox"
java -jar target/modclose-1.0.0.jar --local-parse nominee "modclose/nomineeRegistry/inbox"
java -jar target/modclose-1.0.0.jar --local-parse ddpi "modclose/ddpiRegistry/inbox"
java -jar target/modclose-1.0.0.jar --local-parse upstox "C:/test/bank.csv" --all
java -jar target/modclose-1.0.0.jar --local-parse fyers "C:/test/email.csv" --limit 10
```

A single file or directory is accepted. Directory scanning is nonrecursive and selects the same filename types as the production inbox scanners. DPD1 filenames must be valid (e.g. `08DPD1UX.01092026`, `08DPD1UX 1Sep2026`, or `08DPD1UX 5 OCT` (missing year defaults to the current local year in offline testing)). Registries use the original OOXML readers, so use Excel `.xlsx`, with BOIDs stored as text. DDPI directory selection also recognizes `.xls` as the existing importer does, but genuine legacy binary `.xls` workbooks are not supported by the reader. Upstox and Fyers logs are classified by CSV headers, not by filename. `--charset` overrides UTF-8 for DPD1, routing and Fyers; the Upstox reader always uses UTF-8. No source files are moved, renamed, modified, or deleted.

By default all records are parsed and counted, while the first 20 records per file (including DPD1 rejected records) are printed. `--all` prints all; `--limit 5` prints the first five; `--limit 0` prints counts only. Output is JSON Lines on stdout; per-file and overall summaries are on stderr. DPD1 counts BOID blocks (not individual changes or unique BOIDs). For fatal errors, an already streamed preview may be partial. Exit codes: 0 success, 1 parse error/rejected record, 2 invalid arguments or no matching input files.

## IntelliJ

Run `com.example.dpd1.local.LocalParseRunner` directly with program arguments such as `logs "C:/test/logs" --all`, working directory project root. Or run `Dpd1Application` with `--local-parse logs "C:/test/logs" --all`. No Spring Boot profile or datasource credentials are needed.

## Limits

This previews production Java readers, not database operations. DPD1 includes raw parsed fields and byte offsets, not merged database account JSON. Upstox includes the parsed `log` JSON and identifiers; `log_old_value`/`log_new_value` are derived by the MySQL function `upstox_extract_value` during normal import and are not executed here. Fyers shows Java-parsed timestamps and old/new values. Nominee/DDPI display their parsed registry fields. The tool does not test MySQL triggers, checkpoints, writes, or matching logic. No PDF parsing changes were made; its existing local runner remains in `BlobTriggerFunction`.

Terminal output contains actual data when you test your own KYC files. Use a private terminal and avoid sharing it unredacted. If saving stdout to a file, choose a location outside monitored inboxes and protect the file.

Normal production run is unchanged:

```powershell
java -jar target/modclose-1.0.0.jar
```

Offline tests:

```powershell
mvn "-Dtest=LocalParseRunnerTest" test
```
