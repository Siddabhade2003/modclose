Processed filename patch (DPD1 / Fyers / Upstox / nominee registry)

Stop the application. Back up the existing project. Merge the src directory
into the root of your existing Maven project, replacing only the three importer
files and adding ProcessedFiles.java. If you customized those importers locally,
compare the archive methods before replacing them. Dpd1Poller.java already has
the requested naming rule and does not need replacement. No database changes,
configuration changes, or file reimports are required.

DPD1_ROOT/processed/08DPD1UX-processed.01092026
DPD1_ROOT/log-processed/audit_logs_INCOME_LOGS_1790834291-processed.csv
UPSTOX_ROOT/processed/Nominee Addition Sep 26-processed.csv
NOMINEE_ROOT/processed/NomineeReg_81800-processed.xlsx

Names in the database remain the original names. Only the archive changes.
New Upstox and nominee files are archived without a hash-named subdirectory.
Their existing SHA-256 duplicate detection and content comparison remain in
place. Identical flat archive targets permit removal of the duplicate input;
different content at the same target is treated as a conflict and the input
is retained. DPD1 and Fyers keep their existing replace-on-archive behavior.
Old archived files are not renamed or moved automatically.

Build: mvn clean package -DskipTests
Run:   java -jar target/dpd1-importer-1.0.0.jar
Use your existing DB and importer environment variables.
