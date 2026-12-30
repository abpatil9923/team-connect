ALTER TABLE employees ADD COLUMN last_seen_at TIMESTAMPTZ;

UPDATE employees
SET last_seen_at = last_login_at
WHERE last_seen_at IS NULL AND last_login_at IS NOT NULL;
