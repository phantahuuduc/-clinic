package vn.songtu.clinic.application.identity;

import java.time.Instant;
import vn.songtu.clinic.application.shared.Role;

public record User(String id, String email, String phone, String passwordHash, String fullName, Role role, Status status,
                   int failedCount, Instant failedSince, Instant lockedUntil, int tokenEpoch) {

    /** INVITED: nhân viên chưa đặt mật khẩu lần đầu. */
    public enum Status { INVITED, ACTIVE, DISABLED }
}
