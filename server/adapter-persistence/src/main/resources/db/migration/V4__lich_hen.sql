CREATE TABLE appointments (
    id               CHAR(13)     NOT NULL PRIMARY KEY,
    code             VARCHAR(10)  NOT NULL,
    qr_token         VARCHAR(43)  NOT NULL,
    patient_id       CHAR(13)     NOT NULL,
    doctor_id        CHAR(13)     NOT NULL,
    service_id       CHAR(13)     NOT NULL,
    shift_id         CHAR(13)     NOT NULL,
    start_at         DATETIME(3)  NOT NULL,
    end_at           DATETIME(3)  NOT NULL,
    status           VARCHAR(12)  NOT NULL,
    source           VARCHAR(8)   NOT NULL,
    price            BIGINT       NOT NULL,
    reason           VARCHAR(500) NULL,
    confirm_deadline DATETIME(3)  NULL,
    reschedule_count INT          NOT NULL DEFAULT 0,
    overbook         BOOLEAN      NOT NULL DEFAULT FALSE,
    cancel_by        VARCHAR(8)   NULL,
    cancel_reason    VARCHAR(300) NULL,
    cancelled_at     DATETIME(3)  NULL,
    checked_in_at    DATETIME(3)  NULL,
    placed_at        DATETIME(3)  NOT NULL,
    created_by       CHAR(13)     NULL,
    created_at       DATETIME(3)  NOT NULL,
    UNIQUE KEY uq_appointment_code (code),
    UNIQUE KEY uq_appointment_qr (qr_token),
    KEY ix_appointment_patient (patient_id, start_at),
    KEY ix_appointment_doctor (doctor_id, start_at),
    KEY ix_appointment_shift (shift_id, status),
    KEY ix_appointment_deadline (status, confirm_deadline),
    KEY ix_appointment_start (start_at),
    CONSTRAINT fk_appointment_patient FOREIGN KEY (patient_id) REFERENCES patients (id),
    CONSTRAINT fk_appointment_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id),
    CONSTRAINT fk_appointment_service FOREIGN KEY (service_id) REFERENCES services (id),
    CONSTRAINT fk_appointment_shift FOREIGN KEY (shift_id) REFERENCES shifts (id),
    CONSTRAINT ck_appointment_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    CONSTRAINT ck_appointment_cancel CHECK ((status = 'CANCELLED') = (cancel_by IS NOT NULL))
);

ALTER TABLE time_slots ADD CONSTRAINT fk_slot_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id);

CREATE TABLE appointment_logs (
    id             CHAR(13)     NOT NULL PRIMARY KEY,
    appointment_id CHAR(13)     NOT NULL,
    action         VARCHAR(20)  NOT NULL,
    from_status    VARCHAR(12)  NULL,
    to_status      VARCHAR(12)  NOT NULL,
    actor_id       CHAR(13)     NULL,
    note           VARCHAR(300) NULL,
    at             DATETIME(3)  NOT NULL,
    KEY ix_log_appointment (appointment_id, at),
    CONSTRAINT fk_log_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id)
);

CREATE TABLE idempotency_keys (
    user_id      CHAR(13)    NOT NULL,
    idem_key     VARCHAR(80) NOT NULL,
    request_hash CHAR(64)    NOT NULL,
    result_id    CHAR(13)    NULL,
    created_at   DATETIME(3) NOT NULL,
    PRIMARY KEY (user_id, idem_key),
    KEY ix_idem_created (created_at)
);

-- Khách không nhận được thư: không có email, thư hỏng, hoặc phòng khám cần báo trực tiếp.
CREATE TABLE call_list (
    id             CHAR(13)     NOT NULL PRIMARY KEY,
    appointment_id CHAR(13)     NOT NULL,
    reason         VARCHAR(20)  NOT NULL,
    result         VARCHAR(20)  NULL,
    note           VARCHAR(200) NULL,
    handled_by     CHAR(13)     NULL,
    handled_at     DATETIME(3)  NULL,
    created_at     DATETIME(3)  NOT NULL,
    UNIQUE KEY uq_call (appointment_id, reason),
    CONSTRAINT fk_call_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id)
);
