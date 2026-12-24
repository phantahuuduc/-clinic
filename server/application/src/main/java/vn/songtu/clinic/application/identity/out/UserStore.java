package vn.songtu.clinic.application.identity.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.identity.LoginGuard;
import vn.songtu.clinic.domain.patient.Gender;

public interface UserStore {

    record PendingRegistration(String email, String phone, String passwordHash, String fullName, LocalDate dob, Gender gender,
                               String policyVersion, String ip) { }

    void insert(User user, Instant now);

    Optional<User> find(String id);

    /** Khóa dòng: đếm số lần sai mật khẩu phải tuần tự. */
    Optional<User> lockByLogin(String emailOrPhone);

    boolean emailTaken(String email);

    boolean phoneTaken(String phone);

    boolean anyWithRole(Role role);

    void saveGuard(String id, LoginGuard guard);

    /** Đặt mật khẩu, kích hoạt nếu đang chờ, và tăng epoch để mọi token cũ mất hiệu lực. */
    void setPassword(String id, String hash);

    void setStatus(String id, User.Status status);

    void savePending(PendingRegistration pending, Instant now);

    Optional<PendingRegistration> takePending(String email);
}
