package vn.songtu.clinic.infra;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.songtu.clinic.application.notification.out.MailSender;

/** Chỉ dùng khi phát triển (MAIL_MODE=log): in thư ra nhật ký thay vì gửi. Thư có thể chứa OTP. */
public final class LogMailSender implements MailSender {

    private static final Logger LOG = LoggerFactory.getLogger(LogMailSender.class);

    @Override
    public void send(String to, String subject, String body) { LOG.info("[THƯ] {} | {}\n{}", to, subject, body); }
}
