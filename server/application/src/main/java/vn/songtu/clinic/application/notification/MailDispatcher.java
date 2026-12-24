package vn.songtu.clinic.application.notification;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import vn.songtu.clinic.application.notification.out.DeliveryFailureListener;
import vn.songtu.clinic.application.notification.out.MailSender;
import vn.songtu.clinic.application.notification.out.Outbox;
import vn.songtu.clinic.application.shared.out.UnitOfWork;

/** Tác vụ gửi thư (SDS 3.7): thử lại sau 1, 5, 15 phút rồi bỏ. */
public final class MailDispatcher {

    private static final List<Duration> BACKOFF = List.of(Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(15));
    private static final int BATCH = 20;

    private final Outbox outbox;
    private final MailSender sender;
    private final DeliveryFailureListener failures;
    private final UnitOfWork tx;
    private final Clock clock;

    public MailDispatcher(Outbox outbox, MailSender sender, DeliveryFailureListener failures, UnitOfWork tx, Clock clock) {
        this.outbox = outbox;
        this.sender = sender;
        this.failures = failures;
        this.tx = tx;
        this.clock = clock;
    }

    /** Mỗi thư một giao dịch: một thư hỏng không kéo theo thư khác, máy chủ tắt giữa chừng chỉ lặp tối đa một thư. */
    public int dispatch() {
        int handled = 0;
        while (handled < BATCH && tx.call(this::one)) handled++;
        return handled;
    }

    private boolean one() {
        List<Outbox.Pending> due = outbox.claimDue(clock.instant(), 1);
        if (due.isEmpty()) return false;
        Outbox.Pending mail = due.getFirst();
        try {
            sender.send(mail.toEmail(), mail.subject(), mail.body());
            outbox.sent(mail.id(), clock.instant());
        } catch (RuntimeException e) {
            if (mail.attempts() < BACKOFF.size()) {
                outbox.retry(mail.id(), clock.instant().plus(BACKOFF.get(mail.attempts())));
            } else {
                outbox.failed(mail.id());
                if (mail.refId() != null) failures.undeliverable(mail.type(), mail.refId());
            }
        }
        return true;
    }
}
