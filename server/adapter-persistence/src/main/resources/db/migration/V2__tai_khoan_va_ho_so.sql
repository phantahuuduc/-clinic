CREATE TABLE counters (
    name  VARCHAR(40) NOT NULL PRIMARY KEY,
    value BIGINT      NOT NULL
);

CREATE TABLE users (
    id            CHAR(13)     NOT NULL PRIMARY KEY,
    email         VARCHAR(120) NOT NULL,
    phone         VARCHAR(10)  NULL,
    password_hash VARCHAR(100) NULL,
    full_name     VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    failed_count  INT          NOT NULL DEFAULT 0,
    failed_since  DATETIME(3)  NULL,
    locked_until  DATETIME(3)  NULL,
    token_epoch   INT          NOT NULL DEFAULT 0,
    created_at    DATETIME(3)  NOT NULL,
    UNIQUE KEY uq_users_email (email),
    UNIQUE KEY uq_users_phone (phone),
    CONSTRAINT ck_users_role CHECK (role IN ('PATIENT', 'RECEPTIONIST', 'DOCTOR', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('INVITED', 'ACTIVE', 'DISABLED'))
);

-- Người chưa xác minh email không chiếm chỗ email hay số điện thoại trong bảng users.
CREATE TABLE pending_registrations (
    email          VARCHAR(120) NOT NULL PRIMARY KEY,
    phone          VARCHAR(10)  NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    full_name      VARCHAR(100) NOT NULL,
    dob            DATE         NOT NULL,
    gender         VARCHAR(10)  NOT NULL,
    policy_version VARCHAR(20)  NOT NULL,
    ip             VARCHAR(45)  NULL,
    created_at     DATETIME(3)  NOT NULL
);

CREATE TABLE refresh_tokens (
    id         CHAR(13)    NOT NULL PRIMARY KEY,
    user_id    CHAR(13)    NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    family_id  CHAR(13)    NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    rotated_at DATETIME(3) NULL,
    revoked_at DATETIME(3) NULL,
    UNIQUE KEY uq_refresh_hash (token_hash),
    KEY ix_refresh_family (family_id),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE one_time_codes (
    id         CHAR(13)     NOT NULL PRIMARY KEY,
    purpose    VARCHAR(20)  NOT NULL,
    subject    VARCHAR(120) NOT NULL,
    code_hash  CHAR(64)     NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    expires_at DATETIME(3)  NOT NULL,
    used_at    DATETIME(3)  NULL,
    KEY ix_codes_subject (purpose, subject),
    KEY ix_codes_hash (purpose, code_hash)
);

CREATE TABLE patients (
    id             CHAR(13)     NOT NULL PRIMARY KEY,
    owner_user_id  CHAR(13)     NULL,
    code           VARCHAR(12)  NOT NULL,
    relation       VARCHAR(10)  NULL,
    full_name      VARCHAR(100) NOT NULL,
    search_name    VARCHAR(100) NOT NULL,
    dob            DATE         NOT NULL,
    gender         VARCHAR(10)  NOT NULL,
    phone          VARCHAR(10)  NULL,
    identity_enc   VARCHAR(200) NULL,
    identity_last4 CHAR(4)      NULL,
    address        VARCHAR(200) NULL,
    guardian_name  VARCHAR(100) NULL,
    allergy_status VARCHAR(10)  NOT NULL DEFAULT 'UNKNOWN',
    chronic_notes  VARCHAR(500) NULL,
    consent_status VARCHAR(10)  NOT NULL DEFAULT 'GRANTED',
    hidden_at      DATETIME(3)  NULL,
    created_at     DATETIME(3)  NOT NULL,
    UNIQUE KEY uq_patients_code (code),
    KEY ix_patients_phone (phone),
    KEY ix_patients_name (search_name),
    CONSTRAINT fk_patients_owner FOREIGN KEY (owner_user_id) REFERENCES users (id)
);

CREATE TABLE patient_allergies (
    id           CHAR(13)     NOT NULL PRIMARY KEY,
    patient_id   CHAR(13)     NOT NULL,
    label        VARCHAR(100) NOT NULL,
    label_search VARCHAR(100) NOT NULL,
    reaction     VARCHAR(200) NULL,
    recorded_by  CHAR(13)     NOT NULL,
    UNIQUE KEY uq_allergy (patient_id, label_search),
    CONSTRAINT fk_allergy_patient FOREIGN KEY (patient_id) REFERENCES patients (id)
);

CREATE TABLE consents (
    id             CHAR(13)    NOT NULL PRIMARY KEY,
    patient_id     CHAR(13)    NOT NULL,
    policy_version VARCHAR(20) NOT NULL,
    action         VARCHAR(10) NOT NULL,
    child_asked    BOOLEAN     NOT NULL DEFAULT FALSE,
    actor_id       CHAR(13)    NOT NULL,
    ip             VARCHAR(45) NULL,
    at             DATETIME(3) NOT NULL,
    CONSTRAINT fk_consents_patient FOREIGN KEY (patient_id) REFERENCES patients (id)
);

CREATE TRIGGER consents_no_update BEFORE UPDATE ON consents
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'consents is append-only';

CREATE TRIGGER consents_no_delete BEFORE DELETE ON consents
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'consents is append-only';

CREATE TABLE email_outbox (
    id         CHAR(13)     NOT NULL PRIMARY KEY,
    dedupe_key VARCHAR(100) NOT NULL,
    type       VARCHAR(30)  NOT NULL,
    to_email   VARCHAR(120) NOT NULL,
    subject    VARCHAR(200) NOT NULL,
    body       TEXT         NOT NULL,
    ref_id     CHAR(13)     NULL,
    send_after DATETIME(3)  NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    status     VARCHAR(10)  NOT NULL DEFAULT 'PENDING',
    sent_at    DATETIME(3)  NULL,
    UNIQUE KEY uq_outbox_dedupe (dedupe_key),
    KEY ix_outbox_due (status, send_after)
);
