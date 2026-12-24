package vn.songtu.clinic.bootstrap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import vn.songtu.clinic.application.booking.in.BookingJobs;
import vn.songtu.clinic.application.notification.MailDispatcher;

/** Tác vụ nền (SDS 3.7). Mỗi tác vụ quét theo điều kiện nên chạy trễ hay chạy lại đều an toàn. */
@Configuration
@EnableScheduling
@ConditionalOnProperty("clinic.jobs")
class Jobs {

    private final MailDispatcher mails;
    private final BookingJobs booking;

    Jobs(MailDispatcher mails, BookingJobs booking) {
        this.mails = mails;
        this.booking = booking;
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT5S")
    void sendMails() { mails.dispatch(); }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT10S")
    void expireUnconfirmed() { booking.expireUnconfirmed(); }

    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT20S")
    void remindAndMarkNoShows() {
        booking.remind();
        booking.markNoShows();
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    void housekeeping() { booking.forgetOldKeys(); }
}
