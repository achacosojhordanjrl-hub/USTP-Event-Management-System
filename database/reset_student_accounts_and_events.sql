-- OPTIONAL ONE-TIME CLEANUP for the Event Manager System.
-- This permanently removes ALL student accounts and ALL posted events.
-- Reports, event registrations, and attendance are also cleared.
-- Admin, SchoolAdmin, and EventManager accounts are preserved.

USE eventmanagement2;
START TRANSACTION;
DELETE FROM Reports;
DELETE FROM Events;
DELETE FROM Student;
COMMIT;

ALTER TABLE Events AUTO_INCREMENT = 1;
ALTER TABLE Student AUTO_INCREMENT = 1;
ALTER TABLE Registrations AUTO_INCREMENT = 1;
ALTER TABLE Attendance AUTO_INCREMENT = 1;
ALTER TABLE Reports AUTO_INCREMENT = 1;
