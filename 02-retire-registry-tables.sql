-- Destructive: run only after backup, successful Java build and VERIFIED dry run.
-- All writers must remain stopped. If verification fails, do not bypass it.
USE `secmark-modclose`;
CALL modclose_retire_registries(1);
-- Run separately only after RETIRED is returned:
-- DROP PROCEDURE modclose_retire_registries;
