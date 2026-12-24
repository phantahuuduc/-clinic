CREATE TABLE reviews (
    id             CHAR(13)     NOT NULL PRIMARY KEY,
    appointment_id CHAR(13)     NOT NULL,
    doctor_id      CHAR(13)     NOT NULL,
    stars          INT          NOT NULL,
    comment        VARCHAR(500) NULL,
    created_at     DATETIME(3)  NOT NULL,
    updated_at     DATETIME(3)  NOT NULL,
    hidden_reason  VARCHAR(300) NULL,
    UNIQUE KEY uq_review_appointment (appointment_id),
    KEY ix_review_doctor (doctor_id, created_at),
    CONSTRAINT fk_review_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id),
    CONSTRAINT fk_review_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id),
    CONSTRAINT ck_review_stars CHECK (stars BETWEEN 1 AND 5)
);
