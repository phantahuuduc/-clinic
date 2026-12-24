package vn.songtu.clinic.bootstrap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import vn.songtu.clinic.application.booking.in.BookingJobs;
import vn.songtu.clinic.application.clinical.in.ClinicalUseCases;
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
    private final ClinicalUseCases clinical;

    Jobs(MailDispatcher mails, BookingJobs booking, ReceptionUseCases reception, ClinicalUseCases clinical) {
        this.mails = mails;
        this.booking = booking;
        this.reception = reception;
        this.clinical = clinical;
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

    /** 8 giờ sáng; máy chủ ngủ quên thì lượt quét sau vẫn bù vì chọn theo ngày, không theo lượt chạy. */
    @Scheduled(cron = "0 0 8-20 * * *", zone = "Asia/Ho_Chi_Minh")
    void followUps() { clinical.sweepFollowUps(); }
}
