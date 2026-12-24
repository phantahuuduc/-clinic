package vn.songtu.clinic.application.notification.out;

public interface MailSender {

    /** Ném ngoại lệ khi gửi hỏng. */
    void send(String to, String subject, String body);
}
