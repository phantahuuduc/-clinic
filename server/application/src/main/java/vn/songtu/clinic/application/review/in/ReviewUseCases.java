package vn.songtu.clinic.application.review.in;

import java.time.Instant;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;

/** DG-01. */
public interface ReviewUseCases {

    /** @param stars null nếu chưa viết
     *  @param open còn viết hoặc sửa được đến {@code closesAt} */
    record MyReview(Integer stars, String comment, boolean open, Instant closesAt) { }

    record PublicReview(String author, int stars, String comment, Instant at) { }

    record AdminReview(String id, String appointmentCode, String patientName, String doctorName, int stars, String comment, Instant createdAt, String hiddenReason) { }

    MyReview mine(Actor actor, String appointmentId);

    /** Viết mới hoặc sửa. */
    MyReview write(Actor actor, String appointmentId, int stars, String comment);

    Page<PublicReview> ofDoctor(String doctorId, int page, int size);

    Page<AdminReview> all(Actor actor, Integer stars, int page, int size);

    /** @param reason lý do ẩn; null để hiện lại */
    void hide(Actor actor, String id, String reason);
}
