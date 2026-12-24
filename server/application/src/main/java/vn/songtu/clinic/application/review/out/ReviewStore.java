package vn.songtu.clinic.application.review.out;

import java.time.Instant;
import java.util.Optional;
import vn.songtu.clinic.application.review.in.ReviewUseCases.AdminReview;
import vn.songtu.clinic.application.shared.Page;

public interface ReviewStore {

    /** Ca đã khám xong. */
    record Visit(String doctorId, Instant completedAt) { }

    record Review(String id, int stars, String comment, Instant createdAt) { }

    record Shown(String fullName, int stars, String comment, Instant createdAt) { }

    Optional<Visit> completedVisit(String appointmentId);

    Optional<Review> byAppointment(String appointmentId);

    /** Sai nếu ca này vừa có đánh giá. */
    boolean insert(String id, String appointmentId, String doctorId, int stars, String comment, Instant now);

    void update(String id, int stars, String comment, Instant now);

    Page<Shown> ofDoctor(String doctorId, int page, int size);

    Page<AdminReview> all(Integer stars, int page, int size);

    boolean hide(String id, String reason);
}
