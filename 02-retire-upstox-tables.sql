-- Destructive step: run only after full backup, successful dry run, and successful Java build.
-- Keep all writers stopped. If CALL fails, do not force DROP and do not start the new importer.
USE `secmark-modclose`;
CALL modclose_retire_upstox(1);
-- Drop the temporary verifier only after the CALL succeeds.
DROP PROCEDURE modclose_retire_upstox;
