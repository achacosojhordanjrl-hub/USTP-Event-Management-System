QR SCAN STUDENT PHOTO UPDATE

When an Event Manager scans a valid registration QR code, the Scan Result avatar now loads
that student's saved profile picture from Student.profile_picture (LONGBLOB).

- The photo is retrieved using the registration encoded in the QR code.
- The query verifies that the registration belongs to an event owned by the logged-in manager
  and that the event is approved.
- The photo is cropped to a circular avatar in the existing Scan Result panel.
- If the student has not uploaded a profile picture, the existing default avatar placeholder
  remains visible.
- No database migration is needed; the project already creates Student.profile_picture.

Build verification: ant clean jar
