-- Run this once against an older eventmanagement2 database if event_image is missing.
USE eventmanagement2;
SET @has_event_image = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='Events' AND column_name='event_image');
SET @ddl = IF(@has_event_image=0, 'ALTER TABLE Events ADD COLUMN event_image LONGBLOB NULL', 'SELECT ''Events.event_image already exists''');
PREPARE ems_stmt FROM @ddl; EXECUTE ems_stmt; DEALLOCATE PREPARE ems_stmt;
SET @has_approval = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='Events' AND column_name='approval_status');
SET @ddl = IF(@has_approval=0, "ALTER TABLE Events ADD COLUMN approval_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'", 'SELECT ''Events.approval_status already exists''');
PREPARE ems_stmt FROM @ddl; EXECUTE ems_stmt; DEALLOCATE PREPARE ems_stmt;
SET @has_message = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='Events' AND column_name='school_admin_message');
SET @ddl = IF(@has_message=0, 'ALTER TABLE Events ADD COLUMN school_admin_message TEXT NULL', 'SELECT ''Events.school_admin_message already exists''');
PREPARE ems_stmt FROM @ddl; EXECUTE ems_stmt; DEALLOCATE PREPARE ems_stmt;

-- Separate report status from the manager's reply text (safe to run more than once).
SET @has_report_status = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='Reports' AND column_name='report_status');
SET @ddl = IF(@has_report_status=0, "ALTER TABLE Reports ADD COLUMN report_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'", 'SELECT \"Reports.report_status already exists\"');
PREPARE ems_stmt FROM @ddl; EXECUTE ems_stmt; DEALLOCATE PREPARE ems_stmt;
UPDATE Reports SET report_status=CASE WHEN manager_reply IS NOT NULL AND TRIM(manager_reply)<>'' THEN 'REPLIED' ELSE 'PENDING' END;
