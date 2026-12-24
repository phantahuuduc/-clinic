package vn.songtu.clinic.bootstrap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import vn.songtu.clinic.application.notification.MailDispatcher;

/** Tác vụ nền (SDS 3.7). Mỗi tác vụ quét theo điều kiện nên chạy trễ hay chạy lại đều an toàn. */
@Configuration
@EnableScheduling
@ConditionalOnProperty("clinic.jobs")
class Jobs {

    private final MailDispatcher mails;

    Jobs(MailDispatcher mails) { this.mails = mails; }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT5S")
    void sendMails() { mails.dispatch(); }
}
