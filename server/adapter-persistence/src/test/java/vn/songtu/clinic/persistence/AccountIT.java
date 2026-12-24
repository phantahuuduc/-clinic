package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.persistence.World.refused;

import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.identity.in.AccountUseCases.Register;
import vn.songtu.clinic.application.identity.in.AccountUseCases.Session;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.patient.Gender;
import vn.songtu.clinic.domain.shared.Ids;

class AccountIT {

    private static final String EMAIL = "ha@khach.test";
    private World w;

    @BeforeEach
    void start() { w = new World(); }

    private static Register form(String email, String phone) {
        return new Register(email, phone, "matkhau1", "Nguyễn Thu Hà", LocalDate.of(1990, 2, 3), Gender.FEMALE, true);
    }

    private Session registered() {
        w.accounts.register(form(EMAIL, "0905550118"), "1.1.1.1");
        return w.accounts.verify(EMAIL, w.otp(EMAIL), "1.1.1.1");
    }

    @Test
    @DisplayName("TK-01: đăng ký, xác minh OTP thì có tài khoản, hồ sơ “Bản thân” và bằng chứng đồng ý")
    void register() {
        Session s = registered();
        var actor = w.accounts.authenticate(s.accessToken(), "1.1.1.1");
        assertEquals(Role.PATIENT, actor.role());
        var profile = w.patients.mine(actor).getFirst();
        assertEquals("BN000001", profile.code());
        assertEquals("Nguyễn Thu Hà", profile.fullName());
        assertEquals(1, w.count("SELECT COUNT(*) FROM consents WHERE action = 'GRANT' AND ip = '1.1.1.1' AND policy_version = '2026-01'"));
        assertEquals(0, w.count("SELECT COUNT(*) FROM email_outbox WHERE body <> ''"), "nội dung thư OTP phải bị xóa sau khi gửi");
    }

    @Test
    @DisplayName("QT-01: không đồng ý hoặc chưa đủ 18 tuổi thì không tạo được tài khoản")
    void consentAndAge() {
        refused("INVALID", () -> w.accounts.register(new Register(EMAIL, "0905550118", "matkhau1", "Hà", LocalDate.of(1990, 1, 1), Gender.FEMALE, false), ""));
        refused("INVALID", () -> w.accounts.register(new Register(EMAIL, "0905550118", "matkhau1", "Hà", World.MONDAY.minusYears(18).plusDays(1), Gender.FEMALE, true), ""));
    }

    @Test
    @DisplayName("TK-01: OTP hết hạn sau 10 phút, sai 5 lần thì mã đúng cũng hỏng")
    void otpLimits() {
        w.accounts.register(form(EMAIL, "0905550118"), "");
        String otp = w.otp(EMAIL);
        w.clock.plus(Duration.ofMinutes(10));
        refused("CODE_INVALID", () -> w.accounts.verify(EMAIL, otp, ""));

        w.accounts.register(form(EMAIL, "0905550118"), "");
        String second = w.otp(EMAIL);
        String wrong = second.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) refused("CODE_INVALID", () -> w.accounts.verify(EMAIL, wrong, ""));
        refused("CODE_INVALID", () -> w.accounts.verify(EMAIL, second, ""));
    }

    @Test
    @DisplayName("TK-01: email và số điện thoại không trùng; người chưa xác minh không giữ chỗ")
    void uniqueness() {
        w.accounts.register(form("ai-do@khach.test", "0905550118"), "");
        registered();
        refused("EMAIL_TAKEN", () -> w.accounts.register(form(EMAIL, "0905550119"), ""));
        refused("PHONE_TAKEN", () -> w.accounts.register(form("khac@khach.test", "+84905550118"), ""));
    }

    @Test
    @DisplayName("QT-22: sai 5 lần thì khóa 15 phút, mật khẩu đúng cũng không vào được, rồi tự mở")
    void lockout() {
        registered();
        for (int i = 0; i < 4; i++) refused("BAD_CREDENTIALS", () -> w.accounts.login(EMAIL, "sai", ""));
        refused("LOGIN_LOCKED", () -> w.accounts.login(EMAIL, "sai", ""));
        refused("LOGIN_LOCKED", () -> w.accounts.login(EMAIL, "matkhau1", ""));
        w.clock.plus(Duration.ofMinutes(15));
        assertEquals("Nguyễn Thu Hà", w.accounts.login("0905 550 118", "matkhau1", "").me().fullName());
        assertEquals(1, w.count("SELECT COUNT(*) FROM audit_logs WHERE action = 'LOGIN_LOCKED'"));
    }

    @Test
    @DisplayName("Token làm mới chỉ dùng một lần; dùng lại token cũ thì cả chuỗi bị thu hồi")
    void refreshRotation() {
        Session first = registered();
        Session second = w.accounts.refresh(first.refreshToken());
        assertNotNull(w.accounts.refresh(first.refreshToken()), "hai thẻ trình duyệt làm mới cùng lúc vẫn được");
        w.clock.plus(Duration.ofSeconds(11));
        refused("SESSION_EXPIRED", () -> w.accounts.refresh(first.refreshToken()));
        refused("SESSION_EXPIRED", () -> w.accounts.refresh(second.refreshToken()));
    }

    @Test
    @DisplayName("TK-02: đăng xuất và hết hạn làm mất hiệu lực phiên")
    void logoutAndExpiry() {
        Session s = registered();
        w.accounts.logout(s.refreshToken());
        refused("SESSION_EXPIRED", () -> w.accounts.refresh(s.refreshToken()));
        w.clock.plus(Duration.ofMinutes(15));
        refused("SESSION_EXPIRED", () -> w.accounts.authenticate(s.accessToken(), ""));
        refused("SESSION_EXPIRED", () -> w.accounts.refresh(null));
    }

    @Test
    @DisplayName("QT-22: quên mật khẩu trả lời như nhau, liên kết dùng một lần trong 15 phút, đăng xuất mọi nơi")
    void resetPassword() {
        Session s = registered();
        int before = w.mailbox.sent.size();
        w.accounts.forgotPassword("khong-co@khach.test", "");
        w.mails.dispatch();
        assertEquals(before, w.mailbox.sent.size());

        w.accounts.forgotPassword(EMAIL, "");
        w.mails.dispatch();
        String token = w.mailbox.lastTo(EMAIL).replaceAll("(?s).*#(\\S+).*", "$1");
        w.accounts.resetPassword(token, "matkhau2");
        refused("SESSION_EXPIRED", () -> w.accounts.authenticate(s.accessToken(), ""));
        refused("SESSION_EXPIRED", () -> w.accounts.refresh(s.refreshToken()));
        refused("CODE_INVALID", () -> w.accounts.resetPassword(token, "matkhau3"));
        assertNotNull(w.accounts.login(EMAIL, "matkhau2", ""));
    }

    @Test
    @DisplayName("TK-03: đổi mật khẩu cần đúng mật khẩu cũ và khác mật khẩu cũ")
    void changePassword() {
        Session s = registered();
        var actor = w.accounts.authenticate(s.accessToken(), "");
        refused("INVALID", () -> w.accounts.changePassword(actor, "sai", "matkhau2"));
        refused("INVALID", () -> w.accounts.changePassword(actor, "matkhau1", "matkhau1"));
        w.accounts.changePassword(actor, "matkhau1", "matkhau2");
        refused("SESSION_EXPIRED", () -> w.accounts.authenticate(s.accessToken(), ""));
    }

    @Test
    @DisplayName("TK-05: chủ phòng khám đầu tiên chỉ được tạo một lần")
    void firstAdmin() {
        w.db.sql("DELETE FROM users WHERE role = 'ADMIN'").update();
        w.accounts.ensureFirstAdmin("chu@songtu.test", "matkhau1", "Chủ");
        w.accounts.ensureFirstAdmin("khac@songtu.test", "matkhau1", "Khác");
        assertEquals(1, w.count("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'"));
        assertEquals(Role.ADMIN, w.accounts.login("chu@songtu.test", "matkhau1", "").me().role());
    }

    @Test
    @DisplayName("Thư mời nhân viên: đặt mật khẩu lần đầu thì kích hoạt")
    void invitation() {
        User u = new User(Ids.next(), "letan@songtu.test", null, null, "Lê Thảo", Role.RECEPTIONIST, User.Status.INVITED, 0, null, null, 0);
        w.userStore.insert(u, w.clock.instant());
        TestDb.TX.run(() -> w.accounts.invite(u));
        refused("BAD_CREDENTIALS", () -> w.accounts.login(u.email(), "matkhau1", ""));
        w.mails.dispatch();
        w.clock.plus(Duration.ofHours(23));
        w.accounts.resetPassword(w.mailbox.lastTo(u.email()).replaceAll("(?s).*#(\\S+).*", "$1"), "matkhau1");
        assertEquals(Role.RECEPTIONIST, w.accounts.login(u.email(), "matkhau1", "").me().role());
    }

    @Test
    void disabledAccountCannotLogin() {
        Session s = registered();
        w.userStore.setStatus(s.me().id(), User.Status.DISABLED);
        refused("ACCOUNT_DISABLED", () -> w.accounts.login(EMAIL, "matkhau1", ""));
        refused("SESSION_EXPIRED", () -> w.accounts.authenticate(s.accessToken(), ""));
    }

    @Test
    @DisplayName("QT-23: thư hỏng được thử lại sau 1, 5, 15 phút rồi mới bỏ")
    void mailRetry() {
        w.outbox.add(new vn.songtu.clinic.application.notification.Mail("k", "REMINDER", "a@b.test", "s", "b", "LICHHEN000001", w.clock.instant()));
        w.outbox.add(new vn.songtu.clinic.application.notification.Mail("k", "REMINDER", "a@b.test", "s", "b", "LICHHEN000001", w.clock.instant()));
        w.mailbox.broken = true;
        for (int minutes : new int[] {1, 5, 15}) {
            assertEquals(1, w.mails.dispatch(), "trùng khóa nên chỉ có một thư");
            assertEquals(0, w.mails.dispatch(), "chưa đến hạn thử lại");
            w.clock.plus(Duration.ofMinutes(minutes));
        }
        assertTrue(w.undeliverable.isEmpty());
        assertEquals(1, w.mails.dispatch());
        assertEquals(java.util.List.of("REMINDER:LICHHEN000001"), w.undeliverable);
        w.clock.plus(Duration.ofDays(1));
        assertEquals(0, w.mails.dispatch());
    }
}
