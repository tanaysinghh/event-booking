-- Bounds every seat count so a booking total (price x tickets) always fits NUMERIC(19,2) (E14, D-15).
ALTER TABLE events ADD CONSTRAINT events_seats_cap_ck CHECK (seats_available <= 1000000);
