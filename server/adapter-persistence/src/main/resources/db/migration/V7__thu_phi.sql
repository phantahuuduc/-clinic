CREATE TABLE cashier_shifts (
    id            CHAR(13)     NOT NULL PRIMARY KEY,
    user_id       CHAR(13)     NOT NULL,
    opened_at     DATETIME(3)  NOT NULL,
    opening_cash  BIGINT       NOT NULL,
    closed_at     DATETIME(3)  NULL,
    expected_cash BIGINT       NULL,
    counted_cash  BIGINT       NULL,
    diff_reason   VARCHAR(300) NULL,
    handover_note VARCHAR(300) NULL,
    -- Mỗi người một ca đang mở: cột này chỉ có giá trị khi ca chưa đóng.
    open_user_id  CHAR(13) GENERATED ALWAYS AS (IF(closed_at IS NULL, user_id, NULL)) STORED,
    UNIQUE KEY uq_open_shift (open_user_id),
    KEY ix_cashier_opened (opened_at),
    CONSTRAINT fk_cashier_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_cashier_opening CHECK (opening_cash >= 0)
);

CREATE TABLE invoices (
    id             CHAR(13)    NOT NULL PRIMARY KEY,
    appointment_id CHAR(13)    NOT NULL,
    patient_id     CHAR(13)    NOT NULL,
    code           VARCHAR(12) NOT NULL,
    status         VARCHAR(10) NOT NULL,
    subtotal       BIGINT      NOT NULL DEFAULT 0,
    discount       BIGINT      NOT NULL DEFAULT 0,
    total          BIGINT      NOT NULL DEFAULT 0,
    paid           BIGINT      NOT NULL DEFAULT 0,
    refunded       BIGINT      NOT NULL DEFAULT 0,
    created_at     DATETIME(3) NOT NULL,
    issued_at      DATETIME(3) NULL,
    UNIQUE KEY uq_invoice_appointment (appointment_id),
    UNIQUE KEY uq_invoice_code (code),
    KEY ix_invoice_status (status, issued_at),
    KEY ix_invoice_patient (patient_id, status),
    CONSTRAINT fk_invoice_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id),
    CONSTRAINT ck_invoice_status CHECK (status IN ('DRAFT', 'ISSUED', 'PARTIAL', 'PAID', 'VOID')),
    CONSTRAINT ck_invoice_total CHECK (total = subtotal - discount AND discount >= 0 AND total >= 0),
    CONSTRAINT ck_invoice_paid CHECK (paid >= 0 AND paid <= total AND refunded >= 0 AND refunded <= paid)
);

CREATE TABLE invoice_lines (
    id         CHAR(13)     NOT NULL PRIMARY KEY,
    invoice_id CHAR(13)     NOT NULL,
    order_id   CHAR(13)     NULL,
    name       VARCHAR(140) NOT NULL,
    amount     BIGINT       NOT NULL,
    KEY ix_line_invoice (invoice_id),
    CONSTRAINT fk_line_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT ck_line_amount CHECK (amount >= 0)
);

CREATE TABLE payments (
    id               CHAR(13)     NOT NULL PRIMARY KEY,
    invoice_id       CHAR(13)     NOT NULL,
    cashier_shift_id CHAR(13)     NOT NULL,
    kind             VARCHAR(8)   NOT NULL,
    method           VARCHAR(10)  NOT NULL,
    amount           BIGINT       NOT NULL,
    bank_ref         VARCHAR(40)  NULL,
    reason           VARCHAR(300) NULL,
    at               DATETIME(3)  NOT NULL,
    UNIQUE KEY uq_payment_ref (bank_ref),
    KEY ix_payment_at (at),
    KEY ix_payment_invoice (invoice_id),
    KEY ix_payment_shift (cashier_shift_id),
    CONSTRAINT fk_payment_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT fk_payment_shift FOREIGN KEY (cashier_shift_id) REFERENCES cashier_shifts (id),
    CONSTRAINT ck_payment_kind CHECK (kind IN ('PAY', 'REFUND')),
    CONSTRAINT ck_payment_method CHECK (method IN ('CASH', 'TRANSFER')),
    CONSTRAINT ck_payment_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_ref CHECK (method = 'CASH' OR bank_ref IS NOT NULL)
);

CREATE TABLE receipts (
    invoice_id  CHAR(13)    NOT NULL PRIMARY KEY,
    number      VARCHAR(12) NOT NULL,
    print_count INT         NOT NULL DEFAULT 0,
    UNIQUE KEY uq_receipt_number (number),
    CONSTRAINT fk_receipt_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id)
);

CREATE TABLE approval_requests (
    id                  CHAR(13)     NOT NULL PRIMARY KEY,
    invoice_id          CHAR(13)     NOT NULL,
    kind                VARCHAR(10)  NOT NULL,
    amount              BIGINT       NOT NULL,
    reason              VARCHAR(300) NOT NULL,
    status              VARCHAR(10)  NOT NULL,
    requested_by        CHAR(13)     NOT NULL,
    requested_at        DATETIME(3)  NOT NULL,
    decided_by          CHAR(13)     NULL,
    decided_at          DATETIME(3)  NULL,
    decision_note       VARCHAR(300) NULL,
    executed_payment_id CHAR(13)     NULL,
    KEY ix_approval_status (status, requested_at),
    KEY ix_approval_invoice (invoice_id),
    CONSTRAINT fk_approval_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    CONSTRAINT ck_approval_kind CHECK (kind IN ('DISCOUNT', 'REFUND')),
    CONSTRAINT ck_approval_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXECUTED')),
    CONSTRAINT ck_approval_amount CHECK (amount > 0)
);
