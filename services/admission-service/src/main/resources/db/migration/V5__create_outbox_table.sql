-- V5: outbox table for the Outbox pattern (atomic event publishing)
CREATE TABLE outbox_events (
    id             UUID PRIMARY KEY,
    aggregate_id   UUID NOT NULL,
    aggregate_type VARCHAR(50) NOT NULL,
    event_type     VARCHAR(60) NOT NULL,
    payload        TEXT NOT NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at   TIMESTAMP,
    attempts       INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_outbox_unpublished ON outbox_events(published_at, created_at);
CREATE INDEX idx_outbox_aggregate ON outbox_events(aggregate_id);


