package vn.songtu.clinic.application.identity;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.identity.OneTimeCodes.Purpose;
import vn.songtu.clinic.application.identity.in.AccountUseCases;
import vn.songtu.clinic.application.identity.in.AuthenticateUseCase;
import vn.songtu.clinic.application.identity.out.AccessTokens;
import vn.songtu.clinic.application.identity.out.PasswordHasher;
import vn.songtu.clinic.application.identity.out.RefreshTokenStore;
import vn.songtu.clinic.application.identity.out.RefreshTokenStore.RefreshToken;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.identity.out.UserStore.PendingRegistration;
import vn.songtu.clinic.application.notification.Mail;
import vn.songtu.clinic.application.notification.out.Outbox;
import vn.songtu.clinic.application.patient.PatientService;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.Secrets;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.domain.identity.LoginGuard;
import vn.songtu.clinic.domain.identity.PasswordPolicy;
import vn.songtu.clinic.domain.patient.AgeRules;
import vn.songtu.clinic.domain.patient.PatientForm;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.BusinessException.Kind;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

public final class AccountService implements AccountUseCases, AuthenticateUseCase {

    static final Duration OTP_TTL = Duration.ofMinutes(10);
    static final Duration RESET_TTL = Duration.ofMinutes(15);
    static final Duration INVITE_TTL = Duration.ofHours(24);
    static final Duration ACCESS_TTL = Duration.ofMinutes(15);
    static final Duration REFRESH_TTL = Duration.ofDays(7);
    /** Hai thẻ trình duyệt cùng làm mới một lúc không phải là đánh cắp token. */
    static final Duration ROTATION_GRACE = Duration.ofSeconds(10);

    private final UserStore users;
    private final RefreshTokenStore refreshTokens;
    private final OneTimeCodes codes;
    private final PasswordHasher hasher;
    private final AccessTokens accessTokens;
    private final PatientService patients;
    private final SettingsStore settings;
    private final Outbox outbox;
    private final RateLimiter limiter;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;
    private final String webUrl;
    private final String decoyHash;

    public AccountService(UserStore users, RefreshTokenStore refreshTokens, OneTimeCodes codes, PasswordHasher hasher, AccessTokens accessTokens,
                          PatientService patients, SettingsStore settings, Outbox outbox, RateLimiter limiter, AuditTrail audit, UnitOfWork tx,
                          Clock clock, String webUrl) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.codes = codes;
        this.hasher = hasher;
        this.accessTokens = accessTokens;
        this.patients = patients;
        this.settings = settings;
        this.outbox = outbox;
        this.limiter = limiter;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
        this.webUrl = webUrl;
        this.decoyHash = hasher.hash(Secrets.token().substring(0, 20));
    }

    @Override
    public void register(Register r, String ip) {
        String email = Text.email(r.email());
        String phone = Text.phone(r.phone());
        PatientForm form = new PatientForm(r.fullName(), r.dob(), r.gender(), r.phone(), null, null, null).normalised();
        Checks c = new Checks().that(email != null, "email", "Email không hợp lệ.");
        PasswordPolicy.require(c, r.password(), "password");
        c.that(r.consent(), "consent", "Cần đồng ý xử lý dữ liệu sức khỏe để tạo tài khoản.")
            .that(r.dob() == null || !AgeRules.needsGuardian(r.dob(), VnTime.date(clock.instant())), "dob",
                "Người dưới 18 tuổi cần cha mẹ hoặc người giám hộ tạo tài khoản.").done();
        form.check(VnTime.date(clock.instant()), true);
        limiter.take("otp:" + email, 3, Duration.ofHours(1));
        String hash = hasher.hash(r.password());
        String otp = Secrets.sixDigits();
        tx.run(() -> {
            refuseTaken(email, phone);
            users.savePending(new PendingRegistration(email, phone, hash, form.fullName(), form.dob(), form.gender(),
                settings.load().info().policyVersion(), ip), clock.instant());
            codes.issue(Purpose.REGISTER, email, otp, clock.instant().plus(OTP_TTL));
            mail("OTP", email, "Mã xác minh tài khoản phòng khám", "Mã xác minh của bạn là " + otp + ". Mã hết hạn sau 10 phút.\n\n"
                + "Nếu bạn không đăng ký tài khoản, hãy bỏ qua thư này.");
        });
    }

    @Override
    public Session verify(String rawEmail, String otp, String ip) {
        String email = Text.email(rawEmail);
        if (email == null) throw BusinessException.invalid("CODE_INVALID", "Mã không đúng hoặc đã hết hạn.");
        codes.consume(Purpose.REGISTER, email, otp);
        return tx.call(() -> {
            PendingRegistration p = users.takePending(email)
                .orElseThrow(() -> BusinessException.invalid("CODE_INVALID", "Mã không đúng hoặc đã hết hạn."));
            refuseTaken(p.email(), p.phone());
            User user = new User(Ids.next(), p.email(), p.phone(), p.passwordHash(), p.fullName(), Role.PATIENT, User.Status.ACTIVE, 0, null, null, 0);
            users.insert(user, clock.instant());
            Actor self = new Actor(user.id(), Role.PATIENT, p.ip() == null ? ip : p.ip());
            patients.createSelf(self, new PatientForm(p.fullName(), p.dob(), p.gender(), p.phone(), null, null, null));
            audit.record(self, "USER_REGISTERED", "user", user.id(), Map.of());
            return open(user, Ids.next());
        });
    }

    @Override
    public Session login(String emailOrPhone, String password, String ip) {
        limiter.take("login:" + ip, 10, Duration.ofMinutes(1));
        String login = Text.email(emailOrPhone) != null ? Text.email(emailOrPhone) : Text.phone(emailOrPhone);
        Instant now = clock.instant();
        // Kết quả được quyết định trong giao dịch, lỗi được ném sau khi số lần sai đã ghi xong.
        Object outcome = tx.call(() -> {
            User u = login == null ? null : users.lockByLogin(login).orElse(null);
            if (u == null) {
                hasher.matches(password == null ? "" : password, decoyHash); // giữ thời gian trả lời như tài khoản có thật
                return badCredentials();
            }
            LoginGuard guard = new LoginGuard(u.failedCount(), u.failedSince(), u.lockedUntil());
            if (guard.lockedAt(now)) return locked(guard);
            if (u.passwordHash() == null || password == null || !hasher.matches(password, u.passwordHash())) {
                LoginGuard next = guard.afterFailure(now);
                users.saveGuard(u.id(), next);
                if (!next.lockedAt(now)) return badCredentials();
                audit.record(new Actor(u.id(), u.role(), ip), "LOGIN_LOCKED", "user", u.id(), Map.of());
                return locked(next);
            }
            if (u.status() != User.Status.ACTIVE) {
                return BusinessException.of(Kind.FORBIDDEN, "ACCOUNT_DISABLED", "Tài khoản đã bị khóa. Liên hệ phòng khám để được hỗ trợ.");
            }
            users.saveGuard(u.id(), LoginGuard.CLEAR);
            return open(u, Ids.next());
        });
        if (outcome instanceof BusinessException e) throw e;
        return (Session) outcome;
    }

    @Override
    public Session refresh(String refreshToken) {
        Instant now = clock.instant();
        Optional<Session> session = refreshToken == null ? Optional.empty() : tx.call(() -> {
            RefreshToken t = refreshTokens.lockByHash(Secrets.hash(refreshToken)).orElse(null);
            if (t == null || t.revokedAt() != null || !t.expiresAt().isAfter(now)) return Optional.empty();
            if (t.rotatedAt() != null && t.rotatedAt().plus(ROTATION_GRACE).isBefore(now)) {
                refreshTokens.revokeFamily(t.familyId(), now); // token cũ bị dùng lại: coi như đã lộ
                audit.record(new Actor(t.userId(), null, null), "REFRESH_REUSED", "user", t.userId(), Map.of());
                return Optional.empty();
            }
            User u = users.find(t.userId()).filter(x -> x.status() == User.Status.ACTIVE).orElse(null);
            if (u == null) return Optional.empty();
            if (t.rotatedAt() == null) refreshTokens.markRotated(t.id(), now);
            return Optional.of(open(u, t.familyId()));
        });
        return session.orElseThrow(AccountService::sessionExpired);
    }

    @Override
    public void logout(String refreshToken) {
        if (refreshToken == null) return;
        tx.run(() -> refreshTokens.lockByHash(Secrets.hash(refreshToken)).ifPresent(t -> refreshTokens.revokeFamily(t.familyId(), clock.instant())));
    }

    @Override
    public void forgotPassword(String rawEmail, String ip) {
        limiter.take("forgot-ip:" + ip, 10, Duration.ofHours(1));
        String email = Text.email(rawEmail);
        if (email == null) return;
        limiter.take("otp:" + email, 3, Duration.ofHours(1));
        // Có tài khoản hay không thì người gọi cũng nhận cùng một câu trả lời (QT-22).
        tx.run(() -> users.lockByLogin(email).filter(u -> u.status() == User.Status.ACTIVE).ifPresent(u -> {
            String token = Secrets.token();
            codes.issue(Purpose.RESET_PASSWORD, u.id(), token, clock.instant().plus(RESET_TTL));
            mail("RESET", email, "Đặt lại mật khẩu tài khoản phòng khám", "Mở liên kết sau trong 15 phút để đặt mật khẩu mới:\n"
                + webUrl + "/dat-mat-khau#" + token + "\n\nNếu bạn không yêu cầu, hãy bỏ qua thư này. Mật khẩu hiện tại vẫn dùng được.");
        }));
    }

    /** Gửi thư mời đặt mật khẩu cho nhân viên mới. Gọi trong giao dịch tạo tài khoản. */
    public void invite(User user) {
        String token = Secrets.token();
        codes.issue(Purpose.INVITE, user.id(), token, clock.instant().plus(INVITE_TTL));
        mail("INVITE", user.email(), "Tài khoản nhân viên phòng khám", "Chào " + user.fullName() + ",\n\nMở liên kết sau trong 24 giờ để đặt mật khẩu:\n"
            + webUrl + "/dat-mat-khau#" + token);
    }

    @Override
    public void resetPassword(String token, String newPassword) {
        Checks c = new Checks();
        PasswordPolicy.require(c, newPassword, "password");
        c.done();
        String hash = hasher.hash(newPassword);
        tx.run(() -> {
            String userId = codeOwner(token);
            users.setPassword(userId, hash);
            users.saveGuard(userId, LoginGuard.CLEAR);
            refreshTokens.revokeAll(userId, clock.instant());
            audit.record(new Actor(userId, null, null), "PASSWORD_RESET", "user", userId, Map.of());
        });
    }

    private String codeOwner(String token) {
        try {
            return codes.consumeByCode(Purpose.RESET_PASSWORD, token, Secrets.hash(String.valueOf(token)));
        } catch (BusinessException notReset) {
            return codes.consumeByCode(Purpose.INVITE, token, Secrets.hash(String.valueOf(token)));
        }
    }

    @Override
    public void changePassword(Actor actor, String current, String next) {
        User u = users.find(actor.userId()).orElseThrow(AccountService::sessionExpired);
        Checks c = new Checks().that(current != null && hasher.matches(current, u.passwordHash()), "current", "Mật khẩu hiện tại không đúng.");
        PasswordPolicy.require(c, next, "password");
        c.that(next == null || !next.equals(current), "password", "Mật khẩu mới phải khác mật khẩu cũ.").done();
        String hash = hasher.hash(next);
        tx.run(() -> {
            users.setPassword(u.id(), hash);
            refreshTokens.revokeAll(u.id(), clock.instant());
            audit.record(actor, "PASSWORD_CHANGED", "user", u.id(), Map.of());
        });
    }

    @Override
    public Me me(Actor actor) { return view(users.find(actor.userId()).orElseThrow(AccountService::sessionExpired)); }

    @Override
    public Actor authenticate(String accessToken, String ip) {
        return accessTokens.read(accessToken)
            .flatMap(claims -> users.find(claims.userId()).filter(u -> u.status() == User.Status.ACTIVE && u.tokenEpoch() == claims.epoch()))
            .map(u -> new Actor(u.id(), u.role(), ip))
            .orElseThrow(AccountService::sessionExpired);
    }

    @Override
    public void ensureFirstAdmin(String rawEmail, String password, String fullName) {
        if (users.anyWithRole(Role.ADMIN)) return;
        String email = Text.email(rawEmail);
        Checks c = new Checks().that(email != null, "email", "ADMIN_EMAIL không hợp lệ.");
        PasswordPolicy.require(c, password, "password");
        c.done();
        String hash = hasher.hash(password);
        tx.run(() -> {
            User admin = new User(Ids.next(), email, null, hash, fullName, Role.ADMIN, User.Status.ACTIVE, 0, null, null, 0);
            users.insert(admin, clock.instant());
            audit.record(Actor.SYSTEM, "FIRST_ADMIN_CREATED", "user", admin.id(), Map.of());
        });
    }

    private Session open(User u, String familyId) {
        Instant now = clock.instant();
        String refresh = Secrets.token();
        refreshTokens.insert(new RefreshToken(Ids.next(), u.id(), Secrets.hash(refresh), familyId, now.plus(REFRESH_TTL), null, null));
        String access = accessTokens.issue(new AccessTokens.Claims(u.id(), u.tokenEpoch()), now.plus(ACCESS_TTL));
        return new Session(access, now.plus(ACCESS_TTL), refresh, now.plus(REFRESH_TTL), view(u));
    }

    private static Me view(User u) { return new Me(u.id(), u.fullName(), u.email(), u.phone(), u.role()); }

    private void refuseTaken(String email, String phone) {
        if (users.emailTaken(email)) throw BusinessException.conflict("EMAIL_TAKEN", "Email này đã có tài khoản. Đăng nhập hoặc dùng quên mật khẩu.");
        if (users.phoneTaken(phone)) throw BusinessException.conflict("PHONE_TAKEN", "Số điện thoại này đã có tài khoản.");
    }

    private void mail(String type, String to, String subject, String body) {
        outbox.add(new Mail(type + ":" + Ids.next(), type, to, subject, body, null, clock.instant()));
    }

    private static BusinessException badCredentials() {
        return BusinessException.of(Kind.UNAUTHENTICATED, "BAD_CREDENTIALS", "Email, số điện thoại hoặc mật khẩu không đúng.");
    }

    private static BusinessException locked(LoginGuard guard) {
        return new BusinessException(Kind.LOCKED, "LOGIN_LOCKED", "Sai mật khẩu quá nhiều lần. Thử lại lúc " + VnTime.time(guard.lockedUntil()) + ".",
            Map.of(), Map.of("until", guard.lockedUntil().toString()));
    }

    private static BusinessException sessionExpired() {
        return BusinessException.of(Kind.UNAUTHENTICATED, "SESSION_EXPIRED", "Phiên đăng nhập đã hết hạn. Đăng nhập lại.");
    }
}
