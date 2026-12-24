CREATE TABLE encounters (
    id             CHAR(13)      NOT NULL PRIMARY KEY,
    appointment_id CHAR(13)      NOT NULL,
    status         VARCHAR(10)   NOT NULL DEFAULT 'DRAFT',
    version        INT           NOT NULL DEFAULT 0,
    vitals         TEXT          NULL,
    symptoms       TEXT          NULL,
    examination    TEXT          NULL,
    diagnosis      TEXT          NULL,
    icd10          VARCHAR(60)   NULL,
    advice         TEXT          NULL,
    weight_kg      DECIMAL(5, 2) NULL,
    companion_name VARCHAR(100)  NULL,
    follow_up_date DATE          NULL,
    follow_up_note VARCHAR(300)  NULL,
    created_at     DATETIME(3)   NOT NULL,
    completed_at   DATETIME(3)   NULL,
    UNIQUE KEY uq_encounter_appointment (appointment_id),
    CONSTRAINT fk_encounter_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id),
    CONSTRAINT ck_encounter_status CHECK (status IN ('DRAFT', 'COMPLETED'))
);

CREATE TABLE encounter_addenda (
    id           CHAR(13)     NOT NULL PRIMARY KEY,
    encounter_id CHAR(13)     NOT NULL,
    content      TEXT         NOT NULL,
    reason       VARCHAR(300) NOT NULL,
    doctor_id    CHAR(13)     NOT NULL,
    at           DATETIME(3)  NOT NULL,
    CONSTRAINT fk_addendum_encounter FOREIGN KEY (encounter_id) REFERENCES encounters (id)
);

CREATE TABLE service_orders (
    id           CHAR(13)     NOT NULL PRIMARY KEY,
    encounter_id CHAR(13)     NOT NULL,
    service_id   CHAR(13)     NOT NULL,
    name         VARCHAR(120) NOT NULL,
    price        BIGINT       NOT NULL,
    in_package   BOOLEAN      NOT NULL DEFAULT FALSE,
    status       VARCHAR(15)  NOT NULL,
    created_at   DATETIME(3)  NOT NULL,
    KEY ix_order_encounter (encounter_id),
    CONSTRAINT fk_order_encounter FOREIGN KEY (encounter_id) REFERENCES encounters (id),
    CONSTRAINT fk_order_service FOREIGN KEY (service_id) REFERENCES services (id),
    CONSTRAINT ck_order_status CHECK (status IN ('ORDERED', 'DONE', 'RESULT_LATER', 'NOT_DONE'))
);

CREATE TABLE attachments (
    id            CHAR(13)     NOT NULL PRIMARY KEY,
    encounter_id  CHAR(13)     NOT NULL,
    order_id      CHAR(13)     NULL,
    storage_key   VARCHAR(60)  NOT NULL,
    original_name VARCHAR(200) NOT NULL,
    mime          VARCHAR(40)  NOT NULL,
    size          BIGINT       NOT NULL,
    sha256        CHAR(64)     NOT NULL,
    created_at    DATETIME(3)  NOT NULL,
    KEY ix_attachment_encounter (encounter_id),
    CONSTRAINT fk_attachment_encounter FOREIGN KEY (encounter_id) REFERENCES encounters (id),
    CONSTRAINT fk_attachment_order FOREIGN KEY (order_id) REFERENCES service_orders (id)
);

CREATE TABLE prescriptions (
    id             CHAR(13)     NOT NULL PRIMARY KEY,
    encounter_id   CHAR(13)     NOT NULL,
    code           VARCHAR(20)  NULL,
    status         VARCHAR(10)  NOT NULL,
    replaces_id    CHAR(13)     NULL,
    replace_reason VARCHAR(300) NULL,
    long_term      BOOLEAN      NOT NULL DEFAULT FALSE,
    note           VARCHAR(500) NULL,
    issued_at      DATETIME(3)  NULL,
    UNIQUE KEY uq_prescription_code (code),
    KEY ix_prescription_encounter (encounter_id),
    CONSTRAINT fk_prescription_encounter FOREIGN KEY (encounter_id) REFERENCES encounters (id),
    CONSTRAINT fk_prescription_replaces FOREIGN KEY (replaces_id) REFERENCES prescriptions (id),
    CONSTRAINT ck_prescription_status CHECK (status IN ('DRAFT', 'ISSUED', 'REPLACED'))
);

CREATE TABLE prescription_items (
    id              CHAR(13)      NOT NULL PRIMARY KEY,
    prescription_id CHAR(13)      NOT NULL,
    position        INT           NOT NULL,
    medicine_id     CHAR(13)      NULL,
    name            VARCHAR(120)  NOT NULL,
    ingredient      VARCHAR(200)  NOT NULL,
    strength        VARCHAR(60)   NOT NULL,
    unit            VARCHAR(20)   NOT NULL,
    route           VARCHAR(40)   NOT NULL,
    morning         DECIMAL(6, 2) NOT NULL DEFAULT 0,
    noon            DECIMAL(6, 2) NOT NULL DEFAULT 0,
    afternoon       DECIMAL(6, 2) NOT NULL DEFAULT 0,
    evening         DECIMAL(6, 2) NOT NULL DEFAULT 0,
    days            INT           NOT NULL,
    quantity        INT           NOT NULL,
    instruction     VARCHAR(300)  NULL,
    allergy_reason  VARCHAR(300)  NULL,
    KEY ix_item_prescription (prescription_id),
    CONSTRAINT fk_item_prescription FOREIGN KEY (prescription_id) REFERENCES prescriptions (id),
    CONSTRAINT ck_item_days CHECK (days BETWEEN 1 AND 90),
    CONSTRAINT ck_item_quantity CHECK (quantity > 0)
);

CREATE TABLE follow_ups (
    id             CHAR(13)     NOT NULL PRIMARY KEY,
    encounter_id   CHAR(13)     NOT NULL,
    patient_id     CHAR(13)     NOT NULL,
    doctor_id      CHAR(13)     NOT NULL,
    service_id     CHAR(13)     NOT NULL,
    suggested_date DATE         NOT NULL,
    note           VARCHAR(300) NULL,
    status         VARCHAR(10)  NOT NULL,
    appointment_id CHAR(13)     NULL,
    UNIQUE KEY uq_follow_up_encounter (encounter_id),
    KEY ix_follow_up_date (status, suggested_date),
    CONSTRAINT fk_follow_up_encounter FOREIGN KEY (encounter_id) REFERENCES encounters (id),
    CONSTRAINT fk_follow_up_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id),
    CONSTRAINT ck_follow_up_status CHECK (status IN ('SUGGESTED', 'BOOKED', 'EXPIRED'))
);

-- Chủ phòng khám mở bệnh án trong tình huống khẩn cấp, có hạn 30 phút.
CREATE TABLE record_access_grants (
    id         CHAR(13)     NOT NULL PRIMARY KEY,
    admin_id   CHAR(13)     NOT NULL,
    patient_id CHAR(13)     NOT NULL,
    reason     VARCHAR(300) NOT NULL,
    created_at DATETIME(3)  NOT NULL,
    expires_at DATETIME(3)  NOT NULL,
    KEY ix_grant (admin_id, patient_id, expires_at),
    CONSTRAINT fk_grant_patient FOREIGN KEY (patient_id) REFERENCES patients (id)
);
