package vn.songtu.clinic.bootstrap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import vn.songtu.clinic.application.booking.in.BookingJobs;
import vn.songtu.clinic.application.notification.MailDispatcher;
import vn.songtu.clinic.application.reception.in.ReceptionUseCases;

/** Tác vụ nền (SDS 3.7). Mỗi tác vụ quét theo điều kiện nên chạy trễ hay chạy lại đều an toàn. */
@Configuration
@EnableScheduling
@ConditionalOnProperty("clinic.jobs")
class Jobs {

    private final MailDispatcher mails;
    private final BookingJobs booking;
    private final ReceptionUseCases reception;

    Jobs(MailDispatcher mails, BookingJobs booking, ReceptionUseCases reception) {
        this.mails = mails;
        this.booking = booking;
        this.reception = reception;
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT5S")
    void sendMails() { mails.dispatch(); }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT10S")
    void expireUnconfirmed() { booking.expireUnconfirmed(); }

    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT20S")
    void sweepAppointments() {
        booking.remind();
        booking.markNoShows();
        reception.closeAbandoned();
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    void housekeeping() { booking.forgetOldKeys(); }
}
