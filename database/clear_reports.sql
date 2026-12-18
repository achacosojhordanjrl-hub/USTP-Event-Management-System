-- Permanently clear existing report/complaint records only.
-- This does NOT delete students, managers, events, registrations, or attendance.
USE eventmanagement2;
START TRANSACTION;
DELETE FROM Reports;
COMMIT;
ALTER TABLE Reports AUTO_INCREMENT = 1;
