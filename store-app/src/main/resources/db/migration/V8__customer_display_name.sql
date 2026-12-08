-- AppUser had no display name at all (username/email/bankAccountId only),
-- so the account dropdown greeting had nothing real to show besides the
-- login username. Nullable: not every future signup flow is guaranteed to
-- collect one, frontend falls back to username when it's absent.
ALTER TABLE app_user ADD COLUMN full_name VARCHAR(255);
UPDATE app_user SET full_name = 'Alex Morgan' WHERE username = 'customer';
