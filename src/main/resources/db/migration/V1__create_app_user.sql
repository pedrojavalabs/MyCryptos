-- "user" is a reserved word in PostgreSQL, hence app_user
CREATE TABLE app_user (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER',
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- usernames and emails are unique regardless of case
CREATE UNIQUE INDEX app_user_username_uk ON app_user (lower(username));
CREATE UNIQUE INDEX app_user_email_uk ON app_user (lower(email));
