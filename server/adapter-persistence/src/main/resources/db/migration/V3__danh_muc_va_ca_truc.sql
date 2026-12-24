CREATE TABLE specialties (
    id          CHAR(13)     NOT NULL PRIMARY KEY,
    name        VARCHAR(80)  NOT NULL,
    description VARCHAR(300) NULL,
    hidden      BOOLEAN      NOT NULL DEFAULT FALSE,
    UNIQUE KEY uq_specialty_name (name)
);

CREATE TABLE rooms (
    id     CHAR(13)    NOT NULL PRIMARY KEY,
    code   VARCHAR(6)  NOT NULL,
    name   VARCHAR(80) NOT NULL,
    kind   VARCHAR(10) NOT NULL,
    hidden BOOLEAN     NOT NULL DEFAULT FALSE,
    UNIQUE KEY uq_room_code (code),
    CONSTRAINT ck_room_kind CHECK (kind IN ('EXAM', 'LAB'))
);

CREATE TABLE services (
    id           CHAR(13)     NOT NULL PRIMARY KEY,
    specialty_id CHAR(13)     NULL,
    name         VARCHAR(120) NOT NULL,
    description  VARCHAR(300) NULL,
    kind         VARCHAR(10)  NOT NULL,
    price        BIGINT       NOT NULL,
    duration_min INT          NOT NULL,
    hidden       BOOLEAN      NOT NULL DEFAULT FALSE,
    UNIQUE KEY uq_service_name (name),
    CONSTRAINT fk_service_specialty FOREIGN KEY (specialty_id) REFERENCES specialties (id),
    CONSTRAINT ck_service_kind CHECK (kind IN ('EXAM', 'PACKAGE', 'ADDON')),
    CONSTRAINT ck_service_price CHECK (price >= 0),
    CONSTRAINT ck_service_duration CHECK (duration_min BETWEEN 5 AND 240)
);

CREATE TABLE package_items (
    package_id CHAR(13) NOT NULL,
    service_id CHAR(13) NOT NULL,
    PRIMARY KEY (package_id, service_id),
    CONSTRAINT fk_item_package FOREIGN KEY (package_id) REFERENCES services (id),
    CONSTRAINT fk_item_service FOREIGN KEY (service_id) REFERENCES services (id)
);

CREATE TABLE doctors (
    id               CHAR(13)     NOT NULL PRIMARY KEY,
    user_id          CHAR(13)     NOT NULL,
    specialty_id     CHAR(13)     NOT NULL,
    title            VARCHAR(40)  NOT NULL,
    search_name      VARCHAR(100) NOT NULL,
    license_no       VARCHAR(40)  NOT NULL,
    bio              VARCHAR(600) NULL,
    practising_since INT          NOT NULL,
    UNIQUE KEY uq_doctor_user (user_id),
    UNIQUE KEY uq_doctor_license (license_no),
    CONSTRAINT fk_doctor_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_doctor_specialty FOREIGN KEY (specialty_id) REFERENCES specialties (id)
);

CREATE TABLE doctor_services (
    doctor_id      CHAR(13) NOT NULL,
    service_id     CHAR(13) NOT NULL,
    price_override BIGINT   NULL,
    PRIMARY KEY (doctor_id, service_id),
    CONSTRAINT fk_ds_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id),
    CONSTRAINT fk_ds_service FOREIGN KEY (service_id) REFERENCES services (id),
    CONSTRAINT ck_ds_price CHECK (price_override IS NULL OR price_override >= 0)
);

CREATE TABLE medicines (
    id          CHAR(13)     NOT NULL PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    search_name VARCHAR(240) NOT NULL,
    ingredient  VARCHAR(200) NOT NULL,
    strength    VARCHAR(60)  NOT NULL,
    unit        VARCHAR(20)  NOT NULL,
    route       VARCHAR(40)  NOT NULL,
    hidden      BOOLEAN      NOT NULL DEFAULT FALSE,
    UNIQUE KEY uq_medicine (name, strength),
    KEY ix_medicine_search (search_name)
);

CREATE TABLE holidays (
    day  DATE         NOT NULL PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

-- DRAFT: bác sĩ đăng ký hoặc chủ phòng khám lưu tạm. RESOLVING: đã khóa, chờ xử lý lịch bị ảnh hưởng.
-- cut_from: từ thời điểm này trở đi ca bị bỏ; bằng start_at nghĩa là hủy cả ca.
CREATE TABLE shifts (
    id            CHAR(13)     NOT NULL PRIMARY KEY,
    doctor_id     CHAR(13)     NOT NULL,
    room_id       CHAR(13)     NOT NULL,
    work_date     DATE         NOT NULL,
    start_at      DATETIME(3)  NOT NULL,
    end_at        DATETIME(3)  NOT NULL,
    slot_min      INT          NOT NULL,
    walk_in_limit INT          NOT NULL,
    status        VARCHAR(12)  NOT NULL,
    series_id     CHAR(13)     NULL,
    delay_min     INT          NOT NULL DEFAULT 0,
    cut_from      DATETIME(3)  NULL,
    cancel_reason VARCHAR(200) NULL,
    KEY ix_shift_date (work_date, status),
    KEY ix_shift_doctor (doctor_id, start_at),
    KEY ix_shift_room (room_id, start_at),
    CONSTRAINT fk_shift_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id),
    CONSTRAINT fk_shift_room FOREIGN KEY (room_id) REFERENCES rooms (id),
    CONSTRAINT ck_shift_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'RESOLVING', 'CANCELLED')),
    CONSTRAINT ck_shift_slot CHECK (slot_min IN (15, 20, 30)),
    CONSTRAINT ck_shift_time CHECK (start_at < end_at)
);

-- Nơi duy nhất giữ quyền sở hữu khung giờ (SDS 3.1).
CREATE TABLE time_slots (
    id             CHAR(13)    NOT NULL PRIMARY KEY,
    shift_id       CHAR(13)    NOT NULL,
    doctor_id      CHAR(13)    NOT NULL,
    start_at       DATETIME(3) NOT NULL,
    end_at         DATETIME(3) NOT NULL,
    status         VARCHAR(8)  NOT NULL,
    appointment_id CHAR(13)    NULL,
    UNIQUE KEY uq_slot (doctor_id, start_at),
    KEY ix_slot_shift (shift_id),
    KEY ix_slot_appointment (appointment_id),
    CONSTRAINT fk_slot_shift FOREIGN KEY (shift_id) REFERENCES shifts (id),
    CONSTRAINT ck_slot_status CHECK (status IN ('OPEN', 'HELD', 'BLOCKED')),
    CONSTRAINT ck_slot_owner CHECK ((status = 'HELD') = (appointment_id IS NOT NULL))
);
