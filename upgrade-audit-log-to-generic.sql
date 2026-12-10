  -- Run this once in MySQL Workbench before using the generic audit-log JAR.
  -- It preserves existing address-log rows and upgrades their data to old_value/new_value.
  USE dpd1;

  DELIMITER $$

  DROP PROCEDURE IF EXISTS upgrade_dpd1_audit_log $$
  CREATE PROCEDURE upgrade_dpd1_audit_log()
  BEGIN
      IF EXISTS (
          SELECT 1 FROM information_schema.columns
          WHERE table_schema = DATABASE()
            AND table_name = 'dpd1_audit_log'
            AND column_name = 'row_number'
      ) THEN
          ALTER TABLE dpd1_audit_log RENAME COLUMN row_number TO record_number;
      END IF;

      IF NOT EXISTS (
          SELECT 1 FROM information_schema.columns
          WHERE table_schema = DATABASE()
            AND table_name = 'dpd1_audit_log'
            AND column_name = 'change_type'
      ) THEN
          ALTER TABLE dpd1_audit_log
              ADD COLUMN change_type VARCHAR(40) NULL AFTER section,
              ADD COLUMN field_name VARCHAR(100) NULL AFTER change_type,
            ADD COLUMN old_value MEDIUMTEXT NULL AFTER log_completed_at,
              ADD COLUMN new_value MEDIUMTEXT NULL AFTER old_value,
              ADD KEY ix_dpd1_audit_change_type (change_type);

          UPDATE dpd1_audit_log
          SET change_type = 'ADDRESS_MOD',
              field_name = 'corresponding_address',
              old_value = old_address,
              new_value = new_address;

          ALTER TABLE dpd1_audit_log
              MODIFY change_type VARCHAR(40) NOT NULL,
              MODIFY field_name VARCHAR(100) NOT NULL;
      END IF;
  END $$

  CALL upgrade_dpd1_audit_log() $$
  DROP PROCEDURE upgrade_dpd1_audit_log $$

  DELIMITER ;
