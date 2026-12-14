-- user-service seed data.
-- No user rows are inserted here on purpose: passwords must be hashed with BCrypt at runtime.
--  * The initial administrator is created by AdminInitializer from ADMIN_EMAIL / ADMIN_PASSWORD / ADMIN_NAME
--    when no administrator exists.
--  * The demo athlete is created by DemoUserInitializer when the "demo" Spring profile is active.
-- This migration keeps the V1 (schema) / V2 (seed) layout shared by every service and normalises any e-mail
-- stored with upper-case characters, which the application always stores in lower case.
UPDATE users SET email = LOWER(email) WHERE email <> LOWER(email);
