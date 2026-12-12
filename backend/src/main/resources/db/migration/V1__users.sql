CREATE TABLE users (
  id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name          VARCHAR(100) NOT NULL,
  email         VARCHAR(254) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role          VARCHAR(10)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
  created_at    TIMESTAMPTZ  NOT NULL,
  CONSTRAINT users_email_uk UNIQUE (email),
  -- The service lower-cases emails; this makes uniqueness case-insensitive even if a caller forgets.
  CONSTRAINT users_email_lower_ck CHECK (email = lower(email))
);
