# DPD1 variable-width modification lines

This patch is based on dpd1-audit-log-day-month-filenames.zip. The same reader is used by offline preview and the production scheduler. The exact-six-fields check in Dpd1Reader and Dpd1Store is removed. The existing positional schema remains segment, sequence, field code, label, old value, new value. At least the first three tokens are needed to identify a change. BOID, byte-size, identifier-length and encoding checks remain. Blank lines inside a BOID block are skipped.

* Standard six-field lines retain their previous JSON format and values.
* Short lines (3–5 fields) are mapped positionally; absent trailing positions are null, not empty strings. `MISSING_FIELDS` flags the assumption.
* Additional empty trailing tokens are preserved and flagged `EXTRA_TRAILING_EMPTY_FIELDS`; the first six are interpreted as before, assuming the extra delimiters are padding.
* Additional nonempty tokens are preserved and flagged `AMBIGUOUS_EXTRA_FIELDS`; old_value and new_value are null because an embedded tilde cannot reliably be assigned to either value without the source format specification. Review these before matching.
* Nonstandard changes include mapping_status, field_count, and raw_fields in terminal output and the dpd1_account.data JSON. No schema or trigger changes are required for this patch. SQL-derived old/new arrays may contain nulls; matching should not interpret nulls as verified matches. Existing duplicate field key behavior remains unchanged.

## Install and test
Stop the application. Extract the source patch into the directory containing pom.xml, retaining paths. Build using `mvn clean package` (requires a working Maven cache/network). Test without MySQL:

```
java -jar target/modclose-1.0.0.jar --local-parse dpd1 "local-test-samples/variable-width-dpd1/08DPD1UX 5 OCT" --all
java -jar target/modclose-1.0.0.jar --local-parse dpd1 "modclose/ddp1/inbox/08DPD1UX 5 OCT" --all
```

Sample expected: parsed=6, rejected=0, displayed=6. The actual four rejected blocks have not been supplied; their full mapping is not verified. For production run `java -jar target/modclose-1.0.0.jar`.

## Previously rejected MySQL imports
If you only ran offline testing, no reset is needed. If the file was already imported into MySQL and is RETRY with saved checkpoint/rejects, restarting alone may resume at the end of the file and retain old rejects. Ask the database administrator to back up and reset that file's DPD1 checkpoint and batch/reject state, with the scheduler stopped and the original unchanged file still in the inbox. Do not delete file_status or file_registry. No automatic reset is performed by this patch. Confirm the state first using SELECT status, checkpoint_offset, next_batch FROM file_status WHERE reference_no=1 AND file_name='08DPD1UX 5 OCT';

## Verification
Compiled all main Java sources using JDK 21 and existing dependency JARs. Ran synthetic offline tests for normal, short, extra empty, ambiguous extra, blank lines, and invalid structural records; tested storage JSON metadata serialization. Added JUnit tests for reader and CLI; full Maven/JDK 25 and live MySQL integration tests remain to be run.
