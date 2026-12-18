-- V12__user_profile.sql
-- Editable user profile fields: first name, last name, nickname, and profile image (resized data URL).

ALTER TABLE users
    ADD COLUMN first_name VARCHAR(80),
    ADD COLUMN last_name  VARCHAR(80),
    ADD COLUMN nickname   VARCHAR(60),
    ADD COLUMN avatar_url TEXT;

UPDATE users
SET first_name = split_part(btrim(full_name), ' ', 1),
    last_name  = NULLIF(btrim(substring(btrim(full_name) FROM position(' ' IN btrim(full_name)) + 1)), '')
WHERE first_name IS NULL
  AND position(' ' IN btrim(full_name)) > 0;

UPDATE users
SET first_name = btrim(full_name)
WHERE first_name IS NULL;
