-- Events are soft-deleted so users keep the history of their cancelled bookings (E11, D-15).
ALTER TABLE events ADD COLUMN deleted_at TIMESTAMPTZ;

-- Codes must be unique among live events only, so a deleted event's code can be reused (E3).
ALTER TABLE events DROP CONSTRAINT events_code_uk;
CREATE UNIQUE INDEX events_code_live_uk ON events (code) WHERE deleted_at IS NULL;

-- Every listing query filters out deleted events.
DROP INDEX events_starts_at_idx;
CREATE INDEX events_starts_at_idx ON events (starts_at) WHERE deleted_at IS NULL;
