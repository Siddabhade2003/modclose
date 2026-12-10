-- Run this once in MySQL Workbench before starting the log-named importer JAR.
USE dpd1;

ALTER TABLE dpd1_audit_log
    CHANGE COLUMN audit_created_at log_created_at DATETIME(6) NULL,
    CHANGE COLUMN audit_completed_at log_completed_at DATETIME(6) NULL;
