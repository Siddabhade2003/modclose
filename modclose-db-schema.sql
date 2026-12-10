-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: secmark-modclose
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `ddpi_registry_file`
--

DROP TABLE IF EXISTS `ddpi_registry_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ddpi_registry_file` (
  `id` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `file_name` varchar(255) NOT NULL,
  `record_count` int unsigned NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_ddpi_file_name` (`file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dpd1_account`
--

DROP TABLE IF EXISTS `dpd1_account`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_account` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `boid` char(16) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `data` json NOT NULL,
  `file_date` longtext,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_dpd1_account_boid_file` (`boid`,`file_name`),
  KEY `fk_status_dpd1_account` (`file_name`),
  CONSTRAINT `fk_status_dpd1_account` FOREIGN KEY (`file_name`) REFERENCES `file_status` (`dpd1_file_name`)
) ENGINE=InnoDB AUTO_INCREMENT=146887 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Temporary view structure for view `dpd1_account_fields`
--

DROP TABLE IF EXISTS `dpd1_account_fields`;
/*!50001 DROP VIEW IF EXISTS `dpd1_account_fields`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `dpd1_account_fields` AS SELECT 
 1 AS `boid`,
 1 AS `field_code`,
 1 AS `field_name`,
 1 AS `old_value`,
 1 AS `new_value`,
 1 AS `segment_code`,
 1 AS `sequence_code`*/;
SET character_set_client = @saved_cs_client;

--
-- Table structure for table `dpd1_account_file`
--

DROP TABLE IF EXISTS `dpd1_account_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_account_file` (
  `account_id` bigint unsigned NOT NULL,
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  PRIMARY KEY (`account_id`,`file_name`),
  KEY `fk_status_dpd1_account_file` (`file_name`),
  CONSTRAINT `dpd1_account_file_ibfk_1` FOREIGN KEY (`account_id`) REFERENCES `dpd1_account` (`id`),
  CONSTRAINT `fk_status_dpd1_account_file` FOREIGN KEY (`file_name`) REFERENCES `file_status` (`dpd1_file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dpd1_audit_log`
--

DROP TABLE IF EXISTS `dpd1_audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_audit_log` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `record_number` bigint NOT NULL,
  `client_id` varchar(64) DEFAULT NULL,
  `boid` char(16) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `pan` varchar(20) DEFAULT NULL,
  `section` varchar(100) DEFAULT NULL,
  `change_type` varchar(40) DEFAULT NULL,
  `field_name` varchar(100) DEFAULT NULL,
  `log_created_at` datetime(6) DEFAULT NULL,
  `log_completed_at` datetime(6) DEFAULT NULL,
  `old_value` mediumtext,
  `new_value` mediumtext,
  `new_address` mediumtext,
  `old_address` mediumtext,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_dpd1_audit_file_record` (`file_name`,`record_number`),
  KEY `ix_dpd1_audit_boid` (`boid`),
  KEY `ix_dpd1_audit_completed_at` (`log_completed_at`),
  KEY `ix_dpd1_audit_change_type` (`change_type`),
  CONSTRAINT `dpd1_audit_log_ibfk_1` FOREIGN KEY (`file_name`) REFERENCES `dpd1_log_file` (`file_name`)
) ENGINE=InnoDB AUTO_INCREMENT=32987 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dpd1_batch`
--

DROP TABLE IF EXISTS `dpd1_batch`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_batch` (
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `batch_no` bigint NOT NULL,
  `end_offset` bigint NOT NULL,
  PRIMARY KEY (`file_name`,`batch_no`),
  CONSTRAINT `fk_status_dpd1_batch` FOREIGN KEY (`file_name`) REFERENCES `file_status` (`dpd1_file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dpd1_batch_failure`
--

DROP TABLE IF EXISTS `dpd1_batch_failure`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_batch_failure` (
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `batch_no` bigint NOT NULL,
  `start_offset` bigint NOT NULL,
  `end_offset` bigint NOT NULL,
  `error_type` varchar(255) NOT NULL,
  PRIMARY KEY (`file_name`,`batch_no`),
  CONSTRAINT `fk_status_dpd1_batch_failure` FOREIGN KEY (`file_name`) REFERENCES `file_status` (`dpd1_file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dpd1_file`
--

DROP TABLE IF EXISTS `dpd1_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_file` (
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `ingest_order` bigint NOT NULL AUTO_INCREMENT,
  `file_size` bigint NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'READY',
  `attempts` int NOT NULL DEFAULT '0',
  `retry_count` int GENERATED ALWAYS AS (greatest((`attempts` - 1),0)) STORED,
  `checkpoint_offset` bigint NOT NULL DEFAULT '0',
  `next_batch` bigint NOT NULL DEFAULT '0',
  `owner_token` char(36) DEFAULT NULL,
  `last_error` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`file_name`),
  UNIQUE KEY `ingest_order` (`ingest_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dpd1_file_legacy_backup`
--

DROP TABLE IF EXISTS `dpd1_file_legacy_backup`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_file_legacy_backup` (
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `ingest_order` bigint NOT NULL AUTO_INCREMENT,
  `file_size` bigint NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'READY',
  `attempts` int NOT NULL DEFAULT '0',
  `retry_count` int GENERATED ALWAYS AS (greatest((`attempts` - 1),0)) STORED,
  `checkpoint_offset` bigint NOT NULL DEFAULT '0',
  `next_batch` bigint NOT NULL DEFAULT '0',
  `owner_token` char(36) DEFAULT NULL,
  `last_error` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`file_name`),
  UNIQUE KEY `ingest_order` (`ingest_order`)
) ENGINE=InnoDB AUTO_INCREMENT=37 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `registry_dpd1_file_ai` AFTER INSERT ON `dpd1_file_legacy_backup` FOR EACH ROW INSERT INTO file_registry (
    file_name,
    file_type,
    file_date,
    source_table,
    source_id,
    created_at
)
VALUES (
    NEW.file_name,
    'DPD1',
    CASE
        WHEN NEW.file_name REGEXP '[.][0-9]{8}$'
        THEN STR_TO_DATE(
            RIGHT(NEW.file_name, 8),
            '%d%m%Y'
        )
        ELSE NULL
    END,
    'dpd1_file',
    NEW.file_name,
    NEW.created_at
)
ON DUPLICATE KEY UPDATE id = file_registry.id */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `registry_dpd1_count_au` AFTER UPDATE ON `dpd1_file_legacy_backup` FOR EACH ROW UPDATE file_registry
SET total_records = (
    SELECT COUNT(*)
    FROM dpd1_account
    WHERE file_name = NEW.file_name
)
WHERE source_table = 'dpd1_file'
AND source_id = NEW.file_name
AND NEW.status = 'COMPLETED' */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `file_data_dpd1_au` AFTER UPDATE ON `dpd1_file_legacy_backup` FOR EACH ROW BEGIN
    DECLARE registry_id BIGINT UNSIGNED DEFAULT NULL;
    IF NEW.status = 'COMPLETED' AND OLD.status <> 'COMPLETED' THEN
        SELECT id INTO registry_id FROM file_registry
        WHERE source_table = 'dpd1_file'
          AND source_id = CONVERT(NEW.file_name USING utf8mb4) COLLATE utf8mb4_bin;
        IF registry_id IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing file_registry entry for file_data_records';
        END IF;
        INSERT INTO file_data_records
    (file_registry_id, source_record_key, boid, ucc, `dpd1`,
     dpd1_old_value, dpd1_new_value, created_at, updated_at)
        SELECT registry_id, a.boid, a.boid, NULL, a.data,
       file_data_dpd1_values(a.data, 'old'), file_data_dpd1_values(a.data, 'new'),
       COALESCE(a.created_at, CURRENT_TIMESTAMP), a.updated_at
        FROM dpd1_account AS a WHERE a.file_name = NEW.file_name
        ON DUPLICATE KEY UPDATE
    boid = VALUES(boid), ucc = VALUES(ucc),
    `dpd1` = VALUES(`dpd1`), dpd1_old_value = VALUES(dpd1_old_value),
    dpd1_new_value = VALUES(dpd1_new_value), updated_at = VALUES(updated_at);
        DELETE d FROM file_data_records AS d
        WHERE d.file_registry_id = registry_id
          AND NOT EXISTS (SELECT 1 FROM dpd1_account AS a
                          WHERE a.file_name = NEW.file_name
                            AND CONVERT(a.boid USING utf8mb4) COLLATE utf8mb4_bin = d.source_record_key);
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `dpd1_log_file`
--

DROP TABLE IF EXISTS `dpd1_log_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_log_file` (
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `file_size` bigint NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'READY',
  `attempts` int NOT NULL DEFAULT '0',
  `retry_count` int GENERATED ALWAYS AS (greatest((`attempts` - 1),0)) STORED,
  `rows_imported` bigint NOT NULL DEFAULT '0',
  `owner_token` char(36) DEFAULT NULL,
  `last_error` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `registry_dpd1_log_file_ai` AFTER INSERT ON `dpd1_log_file` FOR EACH ROW INSERT INTO file_registry (
    file_name,
    file_type,
    file_date,
    source_table,
    source_id,
    created_at
)
VALUES (
    NEW.file_name,
    'LOG',
    NULL,
    'dpd1_log_file',
    NEW.file_name,
    NEW.created_at
)
ON DUPLICATE KEY UPDATE id = file_registry.id */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `registry_fyers_count_au` AFTER UPDATE ON `dpd1_log_file` FOR EACH ROW UPDATE file_registry
SET total_records = NEW.rows_imported
WHERE source_table = 'dpd1_log_file'
AND source_id = NEW.file_name
AND NEW.status = 'COMPLETED' */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `file_data_fyers_au` AFTER UPDATE ON `dpd1_log_file` FOR EACH ROW BEGIN
    DECLARE registry_id BIGINT UNSIGNED DEFAULT NULL;
    IF NEW.status = 'COMPLETED' AND OLD.status <> 'COMPLETED' THEN
        SELECT id INTO registry_id FROM file_registry
        WHERE source_table = 'dpd1_log_file'
          AND source_id = CONVERT(NEW.file_name USING utf8mb4) COLLATE utf8mb4_bin;
        IF registry_id IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing file_registry entry for file_data_records';
        END IF;
        INSERT INTO file_data_records
    (file_registry_id, source_record_key, boid, ucc, `log`,
     log_old_value, log_new_value, created_at, updated_at)
        SELECT registry_id, CAST(a.record_number AS CHAR), a.boid, NULL,
       JSON_OBJECT('client_id', a.client_id, 'boid', a.boid, 'pan', a.pan,
                   'section', a.section, 'change_type', a.change_type,
                   'field_name', a.field_name, 'log_created_at', a.log_created_at,
                   'log_completed_at', a.log_completed_at,
                   'old_value', a.old_value, 'new_value', a.new_value),
       a.old_value, a.new_value, COALESCE(a.created_at, CURRENT_TIMESTAMP), a.updated_at
        FROM dpd1_audit_log AS a WHERE a.file_name = NEW.file_name
        ON DUPLICATE KEY UPDATE
    boid = VALUES(boid), ucc = VALUES(ucc),
    `log` = VALUES(`log`), log_old_value = VALUES(log_old_value),
    log_new_value = VALUES(log_new_value), updated_at = VALUES(updated_at);
        DELETE d FROM file_data_records AS d
        WHERE d.file_registry_id = registry_id
          AND NOT EXISTS (SELECT 1 FROM dpd1_audit_log AS a
                          WHERE a.file_name = NEW.file_name
                            AND CONVERT(CAST(a.record_number AS CHAR) USING utf8mb4) COLLATE utf8mb4_bin = d.source_record_key);
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `dpd1_reject`
--

DROP TABLE IF EXISTS `dpd1_reject`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dpd1_reject` (
  `file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `record_offset` bigint NOT NULL,
  `reason` varchar(1000) NOT NULL,
  `raw_record` mediumtext NOT NULL,
  PRIMARY KEY (`file_name`,`record_offset`),
  CONSTRAINT `fk_status_dpd1_reject` FOREIGN KEY (`file_name`) REFERENCES `file_status` (`dpd1_file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `file_data`
--

DROP TABLE IF EXISTS `file_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `file_data` (
  `boid` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  `ucc` varchar(64) DEFAULT NULL,
  `reference_no` varchar(7) GENERATED ALWAYS AS (concat_ws(_utf8mb4',',if((`dpd1` is not null),_utf8mb4'1',NULL),if((`log` is not null),_utf8mb4'2',NULL),if((`nominee_registry` is not null),_utf8mb4'3',NULL),if((`ddpi_registry` is not null),_utf8mb4'4',NULL))) STORED,
  `dpd1` json DEFAULT NULL,
  `dpd1_old_value` json DEFAULT NULL,
  `dpd1_new_value` json DEFAULT NULL,
  `log` json DEFAULT NULL,
  `log_old_value` json DEFAULT NULL,
  `log_new_value` json DEFAULT NULL,
  `nominee_registry` json DEFAULT NULL,
  `ddpi_registry` json DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `ucc_by_record` json NOT NULL /*!80023 INVISIBLE */,
  PRIMARY KEY (`boid`),
  KEY `ix_boid_ucc` (`ucc`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `file_data_records`
--

DROP TABLE IF EXISTS `file_data_records`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `file_data_records` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `file_registry_id` bigint unsigned NOT NULL,
  `reference_no` int NOT NULL DEFAULT '0',
  `boid` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  `ucc` varchar(64) DEFAULT NULL,
  `dpd1` json DEFAULT NULL,
  `dpd1_old_value` longtext,
  `dpd1_new_value` longtext,
  `log` json DEFAULT NULL,
  `log_old_value` longtext,
  `log_new_value` longtext,
  `nominee_registry` json DEFAULT NULL,
  `ddpi_registry` json DEFAULT NULL,
  `nominee_registry_old_value` longtext,
  `nominee_registry_new_value` longtext,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `source_record_key` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL /*!80023 INVISIBLE */,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_file_data_record` (`file_registry_id`,`source_record_key`),
  KEY `ix_fd_records_boid` (`boid`),
  CONSTRAINT `fk_fd_records_registry` FOREIGN KEY (`file_registry_id`) REFERENCES `file_registry` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=252181 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `file_data_registry_bi` BEFORE INSERT ON `file_data_records` FOR EACH ROW BEGIN
    DECLARE v_ref INT DEFAULT NULL;
    SELECT reference_no INTO v_ref FROM file_registry WHERE id=NEW.file_registry_id;
    IF v_ref IS NULL OR v_ref NOT IN (1,2,3,4) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unmapped file registry reference';
    END IF;
    SET NEW.reference_no=v_ref;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `boid_detail_ai` AFTER INSERT ON `file_data_records` FOR EACH ROW BEGIN
    CALL boid_put_record(NEW.boid,NEW.ucc,NEW.id,NEW.file_registry_id,NEW.reference_no,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1 WHEN 2 THEN NEW.`log` WHEN 3 THEN NEW.nominee_registry WHEN 4 THEN NEW.ddpi_registry END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_old_value WHEN 2 THEN NEW.log_old_value END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_new_value WHEN 2 THEN NEW.log_new_value END,
        NEW.created_at,NEW.updated_at);
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `file_data_registry_bu` BEFORE UPDATE ON `file_data_records` FOR EACH ROW BEGIN
    DECLARE v_ref INT DEFAULT NULL;
    SELECT reference_no INTO v_ref FROM file_registry WHERE id=NEW.file_registry_id;
    IF v_ref IS NULL OR v_ref NOT IN (1,2,3,4) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Unmapped file registry reference';
    END IF;
    SET NEW.reference_no=v_ref;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `boid_detail_au` AFTER UPDATE ON `file_data_records` FOR EACH ROW BEGIN
    IF NOT (OLD.boid <=> NEW.boid AND OLD.reference_no <=> NEW.reference_no AND OLD.id <=> NEW.id) THEN
        CALL boid_remove_record(OLD.boid,OLD.id);
    END IF;
    CALL boid_put_record(NEW.boid,NEW.ucc,NEW.id,NEW.file_registry_id,NEW.reference_no,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1 WHEN 2 THEN NEW.`log` WHEN 3 THEN NEW.nominee_registry WHEN 4 THEN NEW.ddpi_registry END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_old_value WHEN 2 THEN NEW.log_old_value END,
        CASE NEW.reference_no WHEN 1 THEN NEW.dpd1_new_value WHEN 2 THEN NEW.log_new_value END,
        NEW.created_at,NEW.updated_at);
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `boid_detail_ad` AFTER DELETE ON `file_data_records` FOR EACH ROW BEGIN
    CALL boid_remove_record(OLD.boid,OLD.id);
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `file_registry`
--

DROP TABLE IF EXISTS `file_registry`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `file_registry` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `reference_no` int GENERATED ALWAYS AS ((case `file_type` when _utf8mb4'DPD1' then 1 when _utf8mb4'LOG' then 2 when _utf8mb4'NOMINEE_REGISTRY' then 3 when _utf8mb4'DDPI_REGISTRY' then 4 else 0 end)) STORED,
  `file_name` varchar(255) NOT NULL,
  `file_type` varchar(50) NOT NULL,
  `file_date` date DEFAULT NULL,
  `total_records` bigint unsigned DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `source_table` varchar(64) NOT NULL /*!80023 INVISIBLE */,
  `source_id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL /*!80023 INVISIBLE */,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_registry_source` (`source_table`,`source_id`)
) ENGINE=InnoDB AUTO_INCREMENT=53 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `file_status`
--

DROP TABLE IF EXISTS `file_status`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `file_status` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
  `reference_no` tinyint unsigned NOT NULL,
  `file_size` bigint unsigned DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'READY',
  `total_records` bigint unsigned DEFAULT NULL,
  `attempts` bigint unsigned DEFAULT '0',
  `retry_count` bigint unsigned GENERATED ALWAYS AS ((case when (`attempts` is null) then NULL when (`attempts` = 0) then 0 else (`attempts` - 1) end)) STORED,
  `last_error` varchar(1000) DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `processed_records` bigint unsigned DEFAULT NULL,
  `content_sha256` char(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL /*!80023 INVISIBLE */,
  `ingest_order` bigint DEFAULT NULL,
  `checkpoint_offset` bigint NOT NULL DEFAULT '0',
  `next_batch` bigint NOT NULL DEFAULT '0',
  `owner_token` char(36) DEFAULT NULL,
  `dpd1_file_name` char(64) CHARACTER SET ascii COLLATE ascii_general_ci GENERATED ALWAYS AS ((case when (`reference_no` = 1) then `file_name` else NULL end)) STORED /*!80023 INVISIBLE */,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_file_status_reference_name` (`reference_no`,`file_name`),
  UNIQUE KEY `uq_file_status_dpd1_name` (`dpd1_file_name`),
  UNIQUE KEY `uq_file_status_ingest_order` (`ingest_order`),
  KEY `ix_file_status_category_state` (`reference_no`,`status`),
  KEY `ix_file_status_updated` (`updated_at`),
  KEY `ix_file_status_content` (`reference_no`,`content_sha256`)
) ENGINE=InnoDB AUTO_INCREMENT=156 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `unified_dpd1_registry_ai` AFTER INSERT ON `file_status` FOR EACH ROW BEGIN
    IF NEW.reference_no=1 THEN
        INSERT INTO file_registry (file_name,file_type,file_date,source_table,source_id,created_at)
        VALUES (NEW.file_name,'DPD1',STR_TO_DATE(RIGHT(NEW.file_name,8),'%d%m%Y'),'dpd1_file',NEW.file_name,NEW.created_at)
        ON DUPLICATE KEY UPDATE id=file_registry.id;
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `unified_dpd1_data_au` AFTER UPDATE ON `file_status` FOR EACH ROW BEGIN
    DECLARE registry_id BIGINT UNSIGNED DEFAULT NULL;
    IF NEW.reference_no = 1 AND NEW.status = 'IMPORTED' AND OLD.status <> 'IMPORTED' THEN
        SELECT id INTO registry_id FROM file_registry
        WHERE source_table = 'dpd1_file'
          AND source_id = CONVERT(NEW.file_name USING utf8mb4) COLLATE utf8mb4_bin;
        IF registry_id IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing file_registry entry for file_data_records';
        END IF;
        INSERT INTO file_data_records
    (file_registry_id, source_record_key, boid, ucc, `dpd1`,
     dpd1_old_value, dpd1_new_value, created_at, updated_at)
        SELECT registry_id, a.boid, a.boid, NULL, a.data,
       file_data_dpd1_values(a.data, 'old'), file_data_dpd1_values(a.data, 'new'),
       COALESCE(a.created_at, CURRENT_TIMESTAMP), a.updated_at
        FROM dpd1_account AS a WHERE a.file_name = CONVERT(NEW.file_name USING ascii) COLLATE ascii_general_ci
        ON DUPLICATE KEY UPDATE
    boid = VALUES(boid), ucc = VALUES(ucc),
    `dpd1` = VALUES(`dpd1`), dpd1_old_value = VALUES(dpd1_old_value),
    dpd1_new_value = VALUES(dpd1_new_value), updated_at = VALUES(updated_at);
        UPDATE file_registry SET total_records=NEW.total_records WHERE id=registry_id;
        DELETE d FROM file_data_records AS d
        WHERE d.file_registry_id = registry_id
          AND NOT EXISTS (SELECT 1 FROM dpd1_account AS a
                          WHERE a.file_name = CONVERT(NEW.file_name USING ascii) COLLATE ascii_general_ci
                            AND CONVERT(a.boid USING utf8mb4) COLLATE utf8mb4_bin = d.source_record_key);
    END IF;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `nominee_registry_file`
--

DROP TABLE IF EXISTS `nominee_registry_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `nominee_registry_file` (
  `id` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `file_name` varchar(255) NOT NULL,
  `record_count` int unsigned NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_nominee_file_name` (`file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `upstox_log_file`
--

DROP TABLE IF EXISTS `upstox_log_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `upstox_log_file` (
  `id` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `file_name` varchar(255) NOT NULL,
  `record_count` int NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_upstox_file_name` (`file_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `registry_upstox_log_file_ai` AFTER INSERT ON `upstox_log_file` FOR EACH ROW INSERT INTO file_registry (
    file_name,
    file_type,
    file_date,
    total_records,
    source_table,
    source_id,
    created_at
)
VALUES (
    NEW.file_name,
    'LOG',
    NULL,
    NEW.record_count,
    'upstox_log_file',
    NEW.id,
    NEW.created_at
)
ON DUPLICATE KEY UPDATE
    total_records = NEW.record_count */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Table structure for table `upstox_modification_log`
--

DROP TABLE IF EXISTS `upstox_modification_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `upstox_modification_log` (
  `request_id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL /*!80023 INVISIBLE */,
  `boid` varchar(32) NOT NULL,
  `ucc` varchar(64) NOT NULL,
  `modtype` varchar(50) DEFAULT NULL,
  `data` json NOT NULL,
  `old_value` longtext,
  `new_value` longtext,
  `received_date` datetime GENERATED ALWAYS AS ((_utf8mb4'1970-01-01 05:30:00' + interval (cast(json_unquote(json_extract(`data`,_utf8mb4'$.receivedDate')) as unsigned) DIV 1000) second)) STORED,
  `file_id` char(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL /*!80023 INVISIBLE */,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`file_id`,`request_id`),
  KEY `idx_boid` (`boid`),
  KEY `idx_ucc` (`ucc`),
  KEY `ix_upstox_request_id` (`request_id`),
  CONSTRAINT `upstox_modification_log_ibfk_1` FOREIGN KEY (`file_id`) REFERENCES `upstox_log_file` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `upstox_modtype_before_insert` BEFORE INSERT ON `upstox_modification_log` FOR EACH ROW BEGIN
    DECLARE source_filename VARCHAR(255);

    SELECT file_name INTO source_filename
    FROM upstox_log_file
    WHERE id = NEW.file_id;

    SET NEW.modtype = CASE
        WHEN LOWER(source_filename) LIKE '%mobile%' THEN 'MOBILE'
        WHEN LOWER(source_filename) LIKE '%email%' THEN 'EMAIL'
        WHEN LOWER(source_filename) LIKE '%bank%' THEN 'BANK'
        WHEN LOWER(source_filename) LIKE '%address%' THEN 'ADDRESS'
        WHEN LOWER(source_filename) LIKE '%nomin%' THEN 'NOMINATION'
        WHEN LOWER(source_filename) LIKE '%income%' THEN 'INCOME'
        WHEN LOWER(source_filename) LIKE '%occupation%' THEN 'OCCUPATION'
        ELSE 'UNKNOWN'
    END;
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `upstox_extract_before_insert` BEFORE INSERT ON `upstox_modification_log` FOR EACH ROW BEGIN

    SET NEW.old_value =
        upstox_extract_value(NEW.data, 'old');

    SET NEW.new_value =
        upstox_extract_value(NEW.data, 'new');

END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `file_data_upstox_ai` AFTER INSERT ON `upstox_modification_log` FOR EACH ROW BEGIN
    DECLARE registry_id BIGINT UNSIGNED DEFAULT NULL;
        SELECT id INTO registry_id FROM file_registry
        WHERE source_table = 'upstox_log_file'
          AND source_id = CONVERT(NEW.file_id USING utf8mb4) COLLATE utf8mb4_bin;
        IF registry_id IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing file_registry entry for file_data_records';
        END IF;
        INSERT INTO file_data_records
    (file_registry_id, source_record_key, boid, ucc, `log`,
     log_old_value, log_new_value, created_at, updated_at)
        VALUES (registry_id, NEW.request_id, NEW.boid, NEW.ucc,
                NEW.data, NEW.old_value, NEW.new_value,
                COALESCE(NEW.created_at, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP)
        ON DUPLICATE KEY UPDATE
    boid = VALUES(boid), ucc = VALUES(ucc),
    `log` = VALUES(`log`), log_old_value = VALUES(log_old_value),
    log_new_value = VALUES(log_new_value), updated_at = VALUES(updated_at);
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
/*!50003 CREATE*/ /*!50017 DEFINER=`root`@`localhost`*/ /*!50003 TRIGGER `file_data_upstox_au` AFTER UPDATE ON `upstox_modification_log` FOR EACH ROW BEGIN
    DECLARE registry_id BIGINT UNSIGNED DEFAULT NULL;
        SELECT id INTO registry_id FROM file_registry
        WHERE source_table = 'upstox_log_file'
          AND source_id = CONVERT(NEW.file_id USING utf8mb4) COLLATE utf8mb4_bin;
        IF registry_id IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing file_registry entry for file_data_records';
        END IF;
        IF NOT (OLD.file_id <=> NEW.file_id AND OLD.request_id <=> NEW.request_id) THEN
            DELETE d FROM file_data_records AS d JOIN file_registry AS r ON r.id = d.file_registry_id
            WHERE r.source_table = 'upstox_log_file'
              AND r.source_id = CONVERT(OLD.file_id USING utf8mb4) COLLATE utf8mb4_bin
              AND d.source_record_key = OLD.request_id;
        END IF;
        INSERT INTO file_data_records
    (file_registry_id, source_record_key, boid, ucc, `log`,
     log_old_value, log_new_value, created_at, updated_at)
        VALUES (registry_id, NEW.request_id, NEW.boid, NEW.ucc,
                NEW.data, NEW.old_value, NEW.new_value,
                COALESCE(NEW.created_at, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP)
        ON DUPLICATE KEY UPDATE
    boid = VALUES(boid), ucc = VALUES(ucc),
    `log` = VALUES(`log`), log_old_value = VALUES(log_old_value),
    log_new_value = VALUES(log_new_value), updated_at = VALUES(updated_at);
END */;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Dumping events for database 'secmark-modclose'
--

--
-- Dumping routines for database 'secmark-modclose'
--
/*!50003 DROP FUNCTION IF EXISTS `boid_log_value_json` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `boid_log_value_json`(p_value LONGTEXT) RETURNS longtext CHARSET utf8mb4
    NO SQL
    DETERMINISTIC
BEGIN
    IF p_value IS NULL THEN RETURN NULL; END IF;
    IF JSON_VALID(p_value) THEN
        IF JSON_TYPE(CAST(p_value AS JSON)) IN ('OBJECT','ARRAY') THEN
            RETURN p_value;
        END IF;
    END IF;
    RETURN JSON_QUOTE(p_value);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `boid_normalize_log_map` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `boid_normalize_log_map`(p_map JSON) RETURNS longtext CHARSET utf8mb4
    NO SQL
    DETERMINISTIC
BEGIN
    DECLARE v_keys JSON;
    DECLARE v_result JSON;
    DECLARE v_path TEXT;
    DECLARE v_value JSON;
    DECLARE v_text LONGTEXT;
    DECLARE i INT DEFAULT 0;
    IF p_map IS NULL THEN RETURN NULL; END IF;
    IF JSON_TYPE(p_map) <> 'OBJECT' THEN RETURN CAST(p_map AS CHAR CHARACTER SET utf8mb4); END IF;
    SET v_result=p_map;
    SET v_keys=JSON_KEYS(p_map);
    WHILE i < JSON_LENGTH(v_keys) DO
        SET v_path=CONCAT('$.',JSON_QUOTE(JSON_UNQUOTE(JSON_EXTRACT(v_keys,CONCAT('$[',i,']')))),'.value');
        SET v_value=JSON_EXTRACT(p_map,v_path);
        IF JSON_TYPE(v_value)='STRING' THEN
            SET v_text=JSON_UNQUOTE(v_value);
            IF JSON_VALID(v_text) THEN
                IF JSON_TYPE(CAST(v_text AS JSON)) IN ('OBJECT','ARRAY') THEN
                    SET v_result=JSON_SET(v_result,v_path,CAST(v_text AS JSON));
                END IF;
            END IF;
        END IF;
        SET i=i+1;
    END WHILE;
    RETURN CAST(v_result AS CHAR CHARACTER SET utf8mb4);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `boid_strip_registry_metadata` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `boid_strip_registry_metadata`(p_doc JSON) RETURNS longtext CHARSET utf8mb4
    NO SQL
    DETERMINISTIC
BEGIN
    DECLARE v_keys JSON;
    DECLARE v_key TEXT;
    DECLARE v_doc JSON;
    DECLARE i INT DEFAULT 0;
    IF p_doc IS NULL THEN RETURN NULL; END IF;
    SET v_doc=p_doc;
    SET v_keys=JSON_KEYS(p_doc);
    WHILE i < COALESCE(JSON_LENGTH(v_keys),0) DO
        SET v_key=JSON_UNQUOTE(JSON_EXTRACT(v_keys,CONCAT('$[',i,']')));
        SET v_doc=JSON_REMOVE(v_doc,CONCAT('$.',JSON_QUOTE(v_key),'.file_registry_id'));
        SET i=i+1;
    END WHILE;
    RETURN CAST(v_doc AS CHAR CHARACTER SET utf8mb4);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `file_data_dpd1_values` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `file_data_dpd1_values`(payload JSON, side_name VARCHAR(3)) RETURNS longtext CHARSET utf8mb4
    NO SQL
    DETERMINISTIC
BEGIN
    DECLARE keys_json JSON;
    DECLARE item_json JSON;
    DECLARE result_json JSON;
    DECLARE field_key TEXT;
    DECLARE i INT DEFAULT 0;
    SET keys_json = JSON_KEYS(payload);
    SET result_json = JSON_ARRAY();
    WHILE i < COALESCE(JSON_LENGTH(keys_json), 0) DO
        SET field_key = JSON_UNQUOTE(JSON_EXTRACT(keys_json, CONCAT('$[', i, ']')));
        SET item_json = JSON_EXTRACT(payload, CONCAT('$.', JSON_QUOTE(field_key)));
        SET result_json = JSON_ARRAY_APPEND(result_json, '$', JSON_OBJECT(
            'segment_code', JSON_EXTRACT(item_json, '$.segment_code'),
            'sequence_code', JSON_EXTRACT(item_json, '$.sequence_code'),
            'field_code', JSON_EXTRACT(item_json, '$.field_code'),
            'field_label', JSON_EXTRACT(item_json, '$.field_label'),
            'value', JSON_EXTRACT(item_json, CONCAT('$.', side_name, '_value'))
        ));
        SET i = i + 1;
    END WHILE;
    RETURN CAST(result_json AS CHAR CHARACTER SET utf8mb4);
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP FUNCTION IF EXISTS `upstox_extract_value` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` FUNCTION `upstox_extract_value`(
    json_data JSON,
    value_type VARCHAR(3)
) RETURNS longtext CHARSET utf8mb4
    NO SQL
    DETERMINISTIC
BEGIN

    DECLARE json_keys JSON;
    DECLARE current_key TEXT;
    DECLARE new_key TEXT;
    DECLARE target_key TEXT;
    DECLARE extracted_value JSON;

    DECLARE result_data JSON;
    DECLARE single_value LONGTEXT;

    DECLARE i INT DEFAULT 0;
    DECLARE total_keys INT DEFAULT 0;
    DECLARE matched_count INT DEFAULT 0;

    SET json_keys = JSON_KEYS(json_data);
    SET total_keys = JSON_LENGTH(json_keys);
    SET result_data = JSON_OBJECT();

    WHILE i < total_keys DO

        SET current_key = JSON_UNQUOTE(
            JSON_EXTRACT(
                json_keys,
                CONCAT('$[', i, ']')
            )
        );

        IF BINARY LEFT(current_key, 3) = 'old'
           AND CHAR_LENGTH(current_key) > 3
           AND current_key NOT IN ('oldPricingPlanTrial')
        THEN

            SET new_key = CONCAT(
                'new',
                SUBSTRING(current_key, 4)
            );

            
            IF JSON_CONTAINS_PATH(
                json_data,
                'one',
                CONCAT('$.', JSON_QUOTE(new_key))
            ) = 1
            THEN

                IF value_type = 'old' THEN
                    SET target_key = current_key;
                ELSE
                    SET target_key = new_key;
                END IF;

                SET extracted_value = JSON_EXTRACT(
                    json_data,
                    CONCAT('$.', JSON_QUOTE(target_key))
                );

                SET single_value =
                    CASE
                        WHEN JSON_TYPE(extracted_value) = 'NULL'
                        THEN NULL
                        ELSE JSON_UNQUOTE(extracted_value)
                    END;

                SET result_data = JSON_SET(
                    result_data,
                    CONCAT(
                        '$.',
                        JSON_QUOTE(SUBSTRING(current_key, 4))
                    ),
                    extracted_value
                );

                SET matched_count = matched_count + 1;

            END IF;

        END IF;

        SET i = i + 1;

    END WHILE;

    IF matched_count = 0 THEN
        RETURN NULL;
    ELSEIF matched_count = 1 THEN
        RETURN single_value;
    ELSE
        RETURN CAST(result_data AS CHAR);
    END IF;

END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `boid_backfill_auto` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `boid_backfill_auto`(IN p_batch_size INT)
    MODIFIES SQL DATA
BEGIN
    DECLARE v_first_missing BIGINT UNSIGNED;
    DECLARE v_last BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_next BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_rows INT DEFAULT 0;
    DECLARE v_total BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_batches BIGINT UNSIGNED DEFAULT 0;

    IF p_batch_size IS NULL OR p_batch_size < 1 OR p_batch_size > 5000 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Batch size must be between 1 and 5000';
    END IF;

    SELECT MIN(s.id) INTO v_first_missing
    FROM file_data_records AS s
    LEFT JOIN file_data AS d ON d.boid = s.boid
    WHERE d.boid IS NULL
       OR COALESCE(JSON_CONTAINS_PATH(
            CASE s.reference_no WHEN 1 THEN d.dpd1 WHEN 2 THEN d.`log` WHEN 3 THEN d.nominee_registry END, 'one',
            CONCAT('$.', JSON_QUOTE(CAST(s.id AS CHAR)))), 0) = 0;

    IF v_first_missing IS NOT NULL THEN
        SET v_last = v_first_missing - 1;
        batch_loop: LOOP
            CALL boid_backfill_batch(v_last, p_batch_size, v_next, v_rows);
            IF v_rows = 0 THEN LEAVE batch_loop; END IF;
            SET v_last = v_next;
            SET v_total = v_total + v_rows;
            SET v_batches = v_batches + 1;
            
            SET @boid_backfill_last_committed_id = v_last;
        END LOOP;
    END IF;

    SELECT v_total AS source_rows_processed_this_run,
           v_batches AS batches_committed,
           (SELECT COUNT(DISTINCT boid) FROM file_data_records) AS expected_boids,
           (SELECT COUNT(*) FROM file_data) AS saved_boids,
           (SELECT COUNT(*) FROM file_data_records) AS source_records,
           (SELECT COALESCE(SUM(COALESCE(JSON_LENGTH(dpd1),0) + COALESCE(JSON_LENGTH(`log`),0) + COALESCE(JSON_LENGTH(nominee_registry),0)),0) FROM file_data) AS saved_record_links;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `boid_backfill_batch` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `boid_backfill_batch`(
    IN p_after BIGINT UNSIGNED,
    IN p_limit INT,
    OUT p_last BIGINT UNSIGNED,
    OUT p_rows INT
)
    MODIFIES SQL DATA
BEGIN
    DECLARE done BOOL DEFAULT FALSE;
    DECLARE b VARCHAR(32);
    DECLARE u VARCHAR(64);
    DECLARE rec BIGINT UNSIGNED;
    DECLARE reg BIGINT UNSIGNED;
    DECLARE ref INT;
    DECLARE payload JSON;
    DECLARE ov LONGTEXT;
    DECLARE nv LONGTEXT;
    DECLARE ct DATETIME;
    DECLARE ut DATETIME;
    DECLARE last_id BIGINT UNSIGNED;
    DECLARE row_count_local INT DEFAULT 0;
    DECLARE cur CURSOR FOR
        SELECT boid, ucc, id, file_registry_id, reference_no,
            CASE reference_no WHEN 1 THEN dpd1 WHEN 2 THEN `log` WHEN 3 THEN nominee_registry END,
            CASE reference_no WHEN 1 THEN dpd1_old_value WHEN 2 THEN log_old_value WHEN 3 THEN nominee_registry_old_value END,
            CASE reference_no WHEN 1 THEN dpd1_new_value WHEN 2 THEN log_new_value WHEN 3 THEN nominee_registry_new_value END,
            created_at, updated_at
        FROM file_data_records
        WHERE id > p_after
        ORDER BY id
        LIMIT p_limit;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = TRUE;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    IF p_after IS NULL OR p_limit IS NULL OR p_limit < 1 OR p_limit > 5000 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Use a nonnegative starting ID and a batch size from 1 to 5000';
    END IF;
    SET last_id = p_after;
    START TRANSACTION;
    OPEN cur;
    read_loop: LOOP
        FETCH cur INTO b, u, rec, reg, ref, payload, ov, nv, ct, ut;
        IF done THEN LEAVE read_loop; END IF;
        CALL boid_put_record(b, u, rec, reg, ref, payload, ov, nv, ct, ut);
        SET last_id = rec;
        SET row_count_local = row_count_local + 1;
    END LOOP;
    CLOSE cur;
    COMMIT;
    SET p_last = last_id;
    SET p_rows = row_count_local;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `boid_clean_log_json` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `boid_clean_log_json`(IN p_batch_size INT)
    MODIFIES SQL DATA
BEGIN
    DECLARE v_last VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT '';
    DECLARE v_end VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
    DECLARE v_rows BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_safe INT DEFAULT 0;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        SET SESSION sql_safe_updates=v_safe;
        RESIGNAL;
    END;
    SET v_safe=@@SESSION.sql_safe_updates;
    IF p_batch_size IS NULL OR p_batch_size<1 OR p_batch_size>5000 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Batch size must be 1 to 5000';
    END IF;
    SET SESSION sql_safe_updates=0;
    batch_loop: LOOP
        SELECT MAX(boid) INTO v_end FROM (
            SELECT boid FROM file_data WHERE boid>v_last ORDER BY boid LIMIT p_batch_size
        ) AS batch_ids;
        IF v_end IS NULL THEN LEAVE batch_loop; END IF;
        START TRANSACTION;
        UPDATE file_data SET
            log_old_value=CAST(boid_normalize_log_map(log_old_value) AS JSON),
            log_new_value=CAST(boid_normalize_log_map(log_new_value) AS JSON),
            updated_at=updated_at
        WHERE boid>v_last AND boid<=v_end
            AND (log_old_value IS NOT NULL OR log_new_value IS NOT NULL);
        SET v_rows=v_rows+ROW_COUNT();
        COMMIT;
        SET v_last=v_end;
    END LOOP;
    SET SESSION sql_safe_updates=v_safe;
    SELECT v_rows AS changed_rows;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `boid_clean_registry_metadata` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `boid_clean_registry_metadata`(IN p_batch_size INT)
    MODIFIES SQL DATA
BEGIN
    DECLARE v_last VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT '';
    DECLARE v_end VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
    DECLARE v_rows BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_batches BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_safe INT DEFAULT 0;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        SET SESSION sql_safe_updates=v_safe;
        RESIGNAL;
    END;
    SET v_safe=@@SESSION.sql_safe_updates;
    IF p_batch_size IS NULL OR p_batch_size<1 OR p_batch_size>5000 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Batch size must be between 1 and 5000';
    END IF;
    SET SESSION sql_safe_updates=0;
    batch_loop: LOOP
        SELECT MAX(boid) INTO v_end FROM (
            SELECT boid FROM file_data WHERE boid>v_last
            ORDER BY boid LIMIT p_batch_size
        ) AS batch_ids;
        IF v_end IS NULL THEN LEAVE batch_loop; END IF;
        START TRANSACTION;
        UPDATE file_data SET
            dpd1=boid_strip_registry_metadata(dpd1),
            dpd1_old_value=boid_strip_registry_metadata(dpd1_old_value),
            dpd1_new_value=boid_strip_registry_metadata(dpd1_new_value),
            `log`=boid_strip_registry_metadata(`log`),
            log_old_value=boid_strip_registry_metadata(log_old_value),
            log_new_value=boid_strip_registry_metadata(log_new_value),
            nominee_registry=boid_strip_registry_metadata(nominee_registry),
            updated_at=updated_at
        WHERE boid>v_last AND boid<=v_end;
        SET v_rows=v_rows+ROW_COUNT();
        COMMIT;
        SET v_last=v_end;
        SET v_batches=v_batches+1;
    END LOOP;
    SET SESSION sql_safe_updates=v_safe;
    SELECT v_batches AS batches_committed,v_rows AS changed_rows;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `boid_initial_backfill` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `boid_initial_backfill`()
    MODIFIES SQL DATA
BEGIN
    DECLARE done BOOL DEFAULT FALSE;
    DECLARE b VARCHAR(32); DECLARE u VARCHAR(64);
    DECLARE rec BIGINT UNSIGNED; DECLARE reg BIGINT UNSIGNED;
    DECLARE ref INT; DECLARE payload JSON; DECLARE ov LONGTEXT; DECLARE nv LONGTEXT;
    DECLARE ct DATETIME; DECLARE ut DATETIME;
    DECLARE cur CURSOR FOR SELECT boid,ucc,id,file_registry_id,reference_no,
        CASE reference_no WHEN 1 THEN dpd1 WHEN 2 THEN `log` WHEN 3 THEN nominee_registry END,
        CASE reference_no WHEN 1 THEN dpd1_old_value WHEN 2 THEN log_old_value WHEN 3 THEN nominee_registry_old_value END,
        CASE reference_no WHEN 1 THEN dpd1_new_value WHEN 2 THEN log_new_value WHEN 3 THEN nominee_registry_new_value END,
        created_at,updated_at FROM file_data_records ORDER BY id;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done=TRUE;
    OPEN cur;
    read_loop: LOOP
        FETCH cur INTO b,u,rec,reg,ref,payload,ov,nv,ct,ut;
        IF done THEN LEAVE read_loop; END IF;
        CALL boid_put_record(b,u,rec,reg,ref,payload,ov,nv,ct,ut);
    END LOOP;
    CLOSE cur;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `boid_put_record` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `boid_put_record`(
    IN p_boid VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin, IN p_ucc VARCHAR(64), IN p_record BIGINT UNSIGNED,
    IN p_registry BIGINT UNSIGNED, IN p_ref INT,
    IN p_payload JSON, IN p_old LONGTEXT, IN p_new LONGTEXT,
    IN p_created DATETIME, IN p_updated DATETIME
)
    MODIFIES SQL DATA
BEGIN
    DECLARE v_path VARCHAR(64);
    IF p_boid IS NULL OR TRIM(p_boid)='' OR p_ref IS NULL OR p_ref NOT IN (1,2,3,4) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Invalid BOID or reference number';
    END IF;
    SET v_path=CONCAT('$.', JSON_QUOTE(CAST(p_record AS CHAR)));
    INSERT INTO file_data (boid, ucc_by_record, created_at, updated_at)
    VALUES (p_boid, JSON_OBJECT(), COALESCE(p_created,CURRENT_TIMESTAMP), COALESCE(p_updated,CURRENT_TIMESTAMP))
    ON DUPLICATE KEY UPDATE boid=file_data.boid;
    UPDATE file_data
    SET ucc_by_record=IF(NULLIF(TRIM(p_ucc),'') IS NULL,
            JSON_REMOVE(ucc_by_record,v_path),JSON_SET(ucc_by_record,v_path,p_ucc)),
        `dpd1`=IF(p_ref=1,JSON_SET(COALESCE(`dpd1`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`dpd1`),
        `dpd1_old_value`=IF(p_ref=1,JSON_SET(COALESCE(`dpd1_old_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',CAST(p_old AS JSON))),`dpd1_old_value`),
        `dpd1_new_value`=IF(p_ref=1,JSON_SET(COALESCE(`dpd1_new_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',CAST(p_new AS JSON))),`dpd1_new_value`),
        `log`=IF(p_ref=2,JSON_SET(COALESCE(`log`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`log`),
        `log_old_value`=IF(p_ref=2,JSON_SET(COALESCE(`log_old_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',CAST(boid_log_value_json(p_old) AS JSON))),`log_old_value`),
        `log_new_value`=IF(p_ref=2,JSON_SET(COALESCE(`log_new_value`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',CAST(boid_log_value_json(p_new) AS JSON))),`log_new_value`),
        `nominee_registry`=IF(p_ref=3,JSON_SET(COALESCE(`nominee_registry`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`nominee_registry`),
        `ddpi_registry`=IF(p_ref=4,JSON_SET(COALESCE(`ddpi_registry`,JSON_OBJECT()),v_path,
            JSON_OBJECT('value',p_payload)),`ddpi_registry`),
        created_at=LEAST(created_at,COALESCE(p_created,created_at)),
        updated_at=GREATEST(updated_at,COALESCE(p_updated,updated_at))
    WHERE boid=p_boid;
    
    UPDATE file_data SET ucc=JSON_UNQUOTE(JSON_EXTRACT(ucc_by_record,
        CONCAT('$.',JSON_QUOTE(JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(ucc_by_record),'$[0]')))))),
        updated_at=updated_at
    WHERE boid=p_boid;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!50003 DROP PROCEDURE IF EXISTS `boid_remove_record` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_0900_ai_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'ONLY_FULL_GROUP_BY,STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE DEFINER=`root`@`localhost` PROCEDURE `boid_remove_record`(IN p_boid VARCHAR(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin, IN p_record BIGINT UNSIGNED)
    MODIFIES SQL DATA
BEGIN
    DECLARE v_path VARCHAR(64);
    SET v_path=CONCAT('$.',JSON_QUOTE(CAST(p_record AS CHAR)));
    UPDATE file_data SET
        ucc_by_record=JSON_REMOVE(ucc_by_record,v_path),
        `dpd1`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`dpd1`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`dpd1`,v_path) END,
        `dpd1_old_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`dpd1_old_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`dpd1_old_value`,v_path) END,
        `dpd1_new_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`dpd1_new_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`dpd1_new_value`,v_path) END,
        `log`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`log`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`log`,v_path) END,
        `log_old_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`log_old_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`log_old_value`,v_path) END,
        `log_new_value`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`log_new_value`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`log_new_value`,v_path) END,
        `nominee_registry`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`nominee_registry`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`nominee_registry`,v_path) END,
        `ddpi_registry`=CASE WHEN JSON_LENGTH(JSON_REMOVE(`ddpi_registry`,v_path))=0 THEN NULL ELSE JSON_REMOVE(`ddpi_registry`,v_path) END,
        updated_at=CURRENT_TIMESTAMP
    WHERE boid=p_boid;
    UPDATE file_data SET ucc=JSON_UNQUOTE(JSON_EXTRACT(ucc_by_record,
        CONCAT('$.',JSON_QUOTE(JSON_UNQUOTE(JSON_EXTRACT(JSON_KEYS(ucc_by_record),'$[0]')))))),
        updated_at=updated_at
    WHERE boid=p_boid;
    DELETE FROM file_data WHERE boid=p_boid AND dpd1 IS NULL AND `log` IS NULL AND nominee_registry IS NULL AND ddpi_registry IS NULL;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;

--
-- Final view structure for view `dpd1_account_fields`
--

/*!50001 DROP VIEW IF EXISTS `dpd1_account_fields`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY INVOKER */
/*!50001 VIEW `dpd1_account_fields` AS select `a`.`boid` AS `boid`,`d`.`field_code` AS `field_code`,`d`.`field_label` AS `field_name`,`d`.`old_value` AS `old_value`,`d`.`new_value` AS `new_value`,`d`.`segment_code` AS `segment_code`,`d`.`sequence_code` AS `sequence_code` from (`dpd1_account` `a` join json_table(`a`.`data`, '$.*' columns (`field_code` varchar(64) character set utf8mb4 path '$.field_code', `field_label` text character set utf8mb4 path '$.field_label', `old_value` mediumtext character set utf8mb4 path '$.old_value', `new_value` mediumtext character set utf8mb4 path '$.new_value', `segment_code` varchar(64) character set utf8mb4 path '$.segment_code', `sequence_code` varchar(64) character set utf8mb4 path '$.sequence_code')) `d` on(true)) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-03 12:02:45
