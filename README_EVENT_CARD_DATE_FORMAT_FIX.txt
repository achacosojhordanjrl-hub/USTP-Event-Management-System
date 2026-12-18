EVENT CARD DATE/TIME DISPLAY FIX

The Student Event Registration cards now format the event schedule as:
Dec 10–12, 2026 | 8:00 AM–5:00 PM

Formatting rules:
- Same day: Dec 10, 2026 | 8:00 AM–5:00 PM
- Same month: Dec 10–12, 2026 | 8:00 AM–5:00 PM
- Different months/years: Dec 30, 2026–Jan 2, 2027 | 8:00 AM–5:00 PM

The schedule text is bold and automatically reduces its font size to fit the existing card width.
No database migration is needed for this display-only formatting update. The existing event_end_datetime field is used.

Build verification: ant clean jar completed successfully.
