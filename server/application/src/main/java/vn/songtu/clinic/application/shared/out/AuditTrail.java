package vn.songtu.clinic.application.shared.out;

import java.util.Map;
import vn.songtu.clinic.application.shared.Actor;

/** Nhật ký chỉ thêm (QT-A4). Không truyền mật khẩu, OTP, số định danh, chẩn đoán vào {@code detail}. */
public interface AuditTrail {

    void record(Actor actor, String action, String entity, String entityId, Map<String, ?> detail);
}
