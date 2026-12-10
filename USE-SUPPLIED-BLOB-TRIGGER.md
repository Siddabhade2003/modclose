# Use the supplied BlobTriggerFunction

The uploaded BlobTriggerFunction (Pasted text(2).txt) is copied byte-for-byte into src/main/java/com/secmark/scrapper/BlobTriggerFunction.java. It already matches the previous corrected project's Java source (line endings differ). No parsing rules or XML templates have been changed.

The scheduler invokes parseLocalDetailed; parseLocal delegates to that same method. The original standalone main/msain uses the same toFieldArrayJson normalization, but may provide a different source folder. Identical PDF bytes, filename, source folder, parser resources and settings are necessary for consistent output. The scheduler retains its flat inbox and empty source-folder context. Upstox content-based inference is already present in the supplied class.

The store persists output only (not rawFields), uses raw extraction internally for identifiers and separates modified non-common fields. The updated test additionally asserts equality between parseLocal and parseLocalDetailed. No database schema changes.

For existing installations, stop the application, back up your code and extract the source patch into the directory containing pom.xml. Keep the existing modclose directory and database settings. Run mvn clean package; only start java -jar target/modclose-1.0.0.jar after BUILD SUCCESS. To reparse an existing PDF, copy it into modclose/pdf/inbox with its original filename. The existing replay logic updates changed JSON with an unchanged file hash.

Validation: all main Java sources compiled with JDK 21 using libraries from the original supplied builds. Eleven standalone smoke checks passed, including local/scheduler API equality, synthetic Upstox extraction, unknown PDF rejection, old/new value filtering, disabled photo verification, and synthetic bank normalization. Full Maven/JDK 25 and live MySQL testing were not performed. The real bank PDF was not supplied, so its extraction accuracy was not verified.
