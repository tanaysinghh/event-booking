CREATE TABLE events (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  code            VARCHAR(20)   NOT NULL,
  name            VARCHAR(120)  NOT NULL,
  venue           VARCHAR(120)  NOT NULL,
  category        VARCHAR(20)   NOT NULL
                  CHECK (category IN ('CONCERT', 'CONFERENCE', 'SPORTS', 'THEATRE', 'OTHER')),
  starts_at       TIMESTAMPTZ   NOT NULL,
  ticket_price    NUMERIC(10,2) NOT NULL CHECK (ticket_price >= 0),
  -- Last line of defence against overselling, whatever the application does (E14).
  seats_available INTEGER       NOT NULL CHECK (seats_available >= 0),
  created_at      TIMESTAMPTZ   NOT NULL,
  updated_at      TIMESTAMPTZ   NOT NULL,
  CONSTRAINT events_code_uk UNIQUE (code),
  CONSTRAINT events_code_upper_ck CHECK (code = upper(code))
);

CREATE INDEX events_starts_at_idx ON events (starts_at);
