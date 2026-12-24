-- Hai bảng mọi tính năng cùng dùng. Quy ước: thời điểm lưu UTC, chữ utf8mb4, khóa 13 ký tự (ADR-0004).

CREATE TABLE settings (
    name       VARCHAR(60)  NOT NULL PRIMARY KEY,
    value      TEXT         NOT NULL,
    updated_at DATETIME(3)  NOT NULL
);

CREATE TABLE audit_logs (
    id        CHAR(13)     NOT NULL PRIMARY KEY,
    at        DATETIME(3)  NOT NULL,
    actor_id  CHAR(13)     NULL,
    action    VARCHAR(60)  NOT NULL,
    entity    VARCHAR(40)  NOT NULL,
    entity_id VARCHAR(60)  NULL,
    detail    TEXT         NULL,
    ip        VARCHAR(45)  NULL,
    KEY ix_audit_at (at),
    KEY ix_audit_entity (entity, entity_id)
);

-- Nhật ký chỉ thêm. Chặn ở CSDL để không phụ thuộc việc cấp quyền đúng hay sai (KIEM-KE mục 20).
CREATE TRIGGER audit_logs_no_update BEFORE UPDATE ON audit_logs
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only';

CREATE TRIGGER audit_logs_no_delete BEFORE DELETE ON audit_logs
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only';
