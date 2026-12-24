package vn.songtu.clinic.application.identity;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import vn.songtu.clinic.application.identity.out.CodeStore;
import vn.songtu.clinic.application.shared.Secrets;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Ids;

/** Mã dùng một lần: OTP đăng ký, liên kết đặt lại mật khẩu, thư mời, mã nối hồ sơ. */
public final class OneTimeCodes {

    public enum Purpose { REGISTER, RESET_PASSWORD, INVITE, LINK_PROFILE }

    static final int MAX_ATTEMPTS = 5;

    private final CodeStore store;
    private final RateLimiter limiter;
    private final UnitOfWork tx;
    private final Clock clock;

    public OneTimeCodes(CodeStore store, RateLimiter limiter, UnitOfWork tx, Clock clock) {
        this.store = store;
        this.limiter = limiter;
        this.tx = tx;
        this.clock = clock;
    }

    /** Mã mới làm mã cũ cùng mục đích mất hiệu lực. */
    public void issue(Purpose purpose, String subject, String code, Instant expiresAt) {
        store.invalidate(purpose.name(), subject, clock.instant());
        store.insert(new CodeStore.Code(Ids.next(), purpose.name(), subject, Secrets.hash(code), 0, expiresAt, null));
    }

    /** Mã 6 số được nhập một mình, không kèm chủ thể, nên phải khác mọi mã còn sống. */
    public String issueUnique(Purpose purpose, String subject, Instant expiresAt) {
        String code;
        do code = Secrets.sixDigits(); while (store.lockByHash(purpose.name(), Secrets.hash(code), clock.instant()).isPresent());
        issue(purpose, subject, code, expiresAt);
        return code;
    }

    /** Kiểm tra OTP của một chủ thể đã biết. Lần nhập sai được ghi lại dù ca sử dụng thất bại. */
    public void consume(Purpose purpose, String subject, String code) {
        boolean ok = tx.call(() -> {
            CodeStore.Code found = store.lockLatest(purpose.name(), subject).orElse(null);
            if (found == null || !found.expiresAt().isAfter(clock.instant()) || found.attempts() >= MAX_ATTEMPTS) return false;
            if (!found.codeHash().equals(Secrets.hash(code == null ? "" : code.strip()))) {
                store.countAttempt(found.id());
                return false;
            }
            store.markUsed(found.id(), clock.instant());
            return true;
        });
        if (!ok) throw BusinessException.invalid("CODE_INVALID", "Mã không đúng hoặc đã hết hạn.");
    }

    /** Tìm chủ thể từ chính mã. {@code who} là người nhập, để chặn dò mã. */
    public String consumeByCode(Purpose purpose, String code, String who) {
        limiter.take("code:" + purpose + ":" + who, 10, Duration.ofMinutes(10));
        return tx.call(() -> store.lockByHash(purpose.name(), Secrets.hash(code == null ? "" : code.strip()), clock.instant()).map(found -> {
            store.markUsed(found.id(), clock.instant());
            return found.subject();
        })).orElseThrow(() -> BusinessException.invalid("CODE_INVALID", "Mã không đúng hoặc đã hết hạn."));
    }
}
