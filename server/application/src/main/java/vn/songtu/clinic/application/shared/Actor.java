package vn.songtu.clinic.application.shared;

import vn.songtu.clinic.domain.shared.BusinessException;

/** Người đang thao tác. {@code ip} chỉ dùng cho nhật ký và bằng chứng đồng ý. */
public record Actor(String userId, Role role, String ip) {

    /** Tác vụ nền không đăng nhập. */
    public static final Actor SYSTEM = new Actor(null, null, null);

    public boolean isStaffDesk() { return role == Role.RECEPTIONIST; }

    /** Lớp chặn thứ hai sau lớp chặn theo đường dẫn: ca sử dụng tự kiểm tra vai trò. */
    public Actor must(Role... allowed) {
        for (Role r : allowed) if (r == role) return this;
        throw BusinessException.forbidden("Tài khoản của bạn không có quyền làm việc này.");
    }
}
