package vn.songtu.clinic.application.identity.in;

import java.time.Instant;
import java.time.LocalDate;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.patient.Gender;

/** TK-01 đến TK-03, TK-05. */
public interface AccountUseCases {

    record Register(String email, String phone, String password, String fullName, LocalDate dob, Gender gender, boolean consent) { }

    record Me(String id, String fullName, String email, String phone, Role role) { }

    record Session(String accessToken, Instant accessExpiresAt, String refreshToken, Instant refreshExpiresAt, Me me) { }

    /** Gửi OTP. Tài khoản chỉ được tạo sau khi xác minh. */
    void register(Register command, String ip);

    Session verify(String email, String otp, String ip);

    Session login(String emailOrPhone, String password, String ip);

    Session refresh(String refreshToken);

    void logout(String refreshToken);

    void forgotPassword(String email, String ip);

    /** Dùng chung cho liên kết quên mật khẩu và thư mời nhân viên. */
    void resetPassword(String token, String newPassword);

    void changePassword(Actor actor, String current, String next);

    Me me(Actor actor);

    /** Tạo chủ phòng khám đầu tiên khi cài đặt; đã có thì không làm gì. */
    void ensureFirstAdmin(String email, String password, String fullName);
}
