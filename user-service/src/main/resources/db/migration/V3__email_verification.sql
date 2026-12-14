-- E-mail verification (D-50). A sign-up stays unverified until its link is opened; only the SHA-256 hash of the
-- link token is stored, with its expiry.

ALTER TABLE users ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE users ADD COLUMN verification_token_hash VARCHAR(64);
ALTER TABLE users ADD COLUMN verification_expires_at TIMESTAMP;
ALTER TABLE users ADD CONSTRAINT uk_users_verification_token UNIQUE (verification_token_hash);

-- Accounts created before verification existed keep working.
UPDATE users SET email_verified = TRUE;
