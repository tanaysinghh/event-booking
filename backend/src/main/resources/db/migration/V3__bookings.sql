CREATE TABLE bookings (
  id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id      BIGINT        NOT NULL REFERENCES users (id),
  event_id     BIGINT        NOT NULL REFERENCES events (id),
  tickets      INTEGER       NOT NULL CHECK (tickets >= 1),
  unit_price   NUMERIC(10,2) NOT NULL CHECK (unit_price >= 0),
  -- 19 digits: the largest valid booking (1,000,000 x 1,000,000) must fit (D-15).
  total_price  NUMERIC(19,2) NOT NULL,
  status       VARCHAR(10)   NOT NULL CHECK (status IN ('CONFIRMED', 'CANCELLED')),
  booked_at    TIMESTAMPTZ   NOT NULL,
  cancelled_at TIMESTAMPTZ,
  CONSTRAINT bookings_total_ck CHECK (total_price = unit_price * tickets),
  CONSTRAINT bookings_cancel_ck CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL))
);

CREATE INDEX bookings_user_idx ON bookings (user_id, booked_at DESC);
CREATE INDEX bookings_event_idx ON bookings (event_id, status);
