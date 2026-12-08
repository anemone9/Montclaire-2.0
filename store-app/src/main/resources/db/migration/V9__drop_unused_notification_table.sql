-- NotificationService now writes to integration_email_outbox (B's confirmed
-- publisher) instead of this table. No foreign keys reference it (standalone
-- per the ERD), and nothing else in the codebase reads from it.
DROP TABLE notification;
