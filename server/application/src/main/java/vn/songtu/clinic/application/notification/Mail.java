package vn.songtu.clinic.application.notification;

import java.time.Instant;

/** @param dedupeKey hai thư cùng khóa chỉ gửi một lần
 *  @param refId lịch hẹn liên quan, để đưa vào danh sách cần gọi khi gửi hỏng (QT-23) */
public record Mail(String dedupeKey, String type, String to, String subject, String body, String refId, Instant sendAfter) { }
