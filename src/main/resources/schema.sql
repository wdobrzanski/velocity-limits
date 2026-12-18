CREATE TABLE load_attempt (
    customer_id    VARCHAR(64)                 NOT NULL,
    load_id        VARCHAR(64)                 NOT NULL,
    amount         DECIMAL(19, 2)              NOT NULL,
    -- Nanosecond precision, so that 23:59:59.9999999 is not rounded into the next day.
    attempted_at   TIMESTAMP(9) WITH TIME ZONE NOT NULL,
    accepted       BOOLEAN                     NOT NULL,
    decline_reason VARCHAR(32),

    CONSTRAINT pk_load_attempt PRIMARY KEY (customer_id, load_id),
    CONSTRAINT ck_load_attempt_amount CHECK (amount > 0),
    CONSTRAINT ck_load_attempt_decision CHECK (accepted = (decline_reason IS NULL))
);

CREATE INDEX ix_load_attempt_customer_time ON load_attempt (customer_id, attempted_at);
