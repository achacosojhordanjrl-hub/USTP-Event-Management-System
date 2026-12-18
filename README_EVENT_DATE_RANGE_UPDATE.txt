EVENT DATE & TIME RANGE UPDATE

The Event Manager Post Event screen now uses four separate inputs:
- Start Date: yyyy-MM-dd (example: 2026-12-10)
- End Date: yyyy-MM-dd (example: 2026-12-12)
- Start Time: h:mm AM/PM (example: 8:00 AM)
- End Time: h:mm AM/PM (example: 5:00 PM)

The system validates that the event end date/time is later than its start date/time.
The preview and event listings display the combined schedule, for example:
2026-12-10 to 2026-12-12 | 08:00 AM - 05:00 PM

Database compatibility:
On the first database connection, DB.ensureCompatibility automatically adds
Events.event_end_datetime (DATETIME NULL) if it does not already exist.
Existing events are preserved; for older records without an end datetime, the
existing event_datetime is used as the displayed end datetime.

No logo, photos, or unrelated frame designs were intentionally changed.
