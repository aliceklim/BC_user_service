-- Keycloak stores the passwords now
ALTER TABLE users DROP COLUMN password;

-- In a new database, Alice and Bob get the same IDs as their logins in Keycloak (infra/keycloak/realm)
UPDATE users SET id = '2dc21914-4dbe-4bcc-ab0d-bea943ec961a'
WHERE email = 'alice@example.com' AND id <> '2dc21914-4dbe-4bcc-ab0d-bea943ec961a';

UPDATE users SET id = '98ccaa32-e736-43be-9745-ecd11276d976'
WHERE email = 'bob@example.com' AND id <> '98ccaa32-e736-43be-9745-ecd11276d976';
