CREATE TABLE ticket_counters (
    room_id   CHAR(13) NOT NULL,
    work_date DATE     NOT NULL,
    last_no   INT      NOT NULL,
    PRIMARY KEY (room_id, work_date),
    CONSTRAINT fk_counter_room FOREIGN KEY (room_id) REFERENCES rooms (id)
);

CREATE TABLE queue_tickets (
    id              CHAR(13)      NOT NULL PRIMARY KEY,
    appointment_id  CHAR(13)      NOT NULL,
    room_id         CHAR(13)      NOT NULL,
    work_date       DATE          NOT NULL,
    number          INT           NOT NULL,
    status          VARCHAR(15)   NOT NULL,
    priority_reason VARCHAR(20)   NULL,
    order_at        DATETIME(3)   NOT NULL,
    call_count      INT           NOT NULL DEFAULT 0,
    called_at       DATETIME(3)   NULL,
    weight_kg       DECIMAL(5, 2) NULL,
    companion_name  VARCHAR(100)  NULL,
    UNIQUE KEY uq_ticket_appointment (appointment_id),
    UNIQUE KEY uq_ticket_number (room_id, work_date, number),
    KEY ix_ticket_day (work_date, status),
    CONSTRAINT fk_ticket_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id),
    CONSTRAINT fk_ticket_room FOREIGN KEY (room_id) REFERENCES rooms (id),
    CONSTRAINT ck_ticket_status CHECK (status IN ('WAITING', 'CALLED', 'IN_ROOM', 'WAITING_RESULT', 'SKIPPED', 'DONE', 'CANCELLED'))
);
