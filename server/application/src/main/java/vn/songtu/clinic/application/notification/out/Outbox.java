package vn.songtu.clinic.application.notification.out;

import java.time.Instant;
import java.util.List;
import vn.songtu.clinic.application.notification.Mail;

/** Hộp thư chờ gửi: ghi cùng giao dịch nghiệp vụ, gửi sau. */
public interface Outbox {

    record Pending(String id, String type, String toEmail, String subject, String body, String refId, int attempts) { }

    void add(Mail mail);

    /** Hủy các thư chưa gửi của một lịch hẹn, ví dụ thư nhắc khi lịch bị hủy. */
    void cancelPending(String refId, String type);

    /** Khóa và lấy thư đến hạn; máy khác đang giữ thì bỏ qua. Phải gọi trong giao dịch. */
    List<Pending> claimDue(Instant now, int limit);

    /** Gửi xong thì xóa nội dung, vì thư có thể chứa mã OTP. */
    void sent(String id, Instant at);

    void retry(String id, Instant sendAfter);

    void failed(String id);
}
