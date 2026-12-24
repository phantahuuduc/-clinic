package vn.songtu.clinic.application.review;

import java.time.Clock;
import java.util.Map;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.review.in.ReviewUseCases;
import vn.songtu.clinic.application.review.out.ReviewStore;
import vn.songtu.clinic.application.review.out.ReviewStore.Review;
import vn.songtu.clinic.application.review.out.ReviewStore.Visit;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.domain.review.ReviewWindow;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;

public final class ReviewService implements ReviewUseCases {

    private final ReviewStore store;
    private final AppointmentStore appointments;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;

    public ReviewService(ReviewStore store, AppointmentStore appointments, AuditTrail audit, UnitOfWork tx, Clock clock) {
        this.store = store;
        this.appointments = appointments;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public MyReview mine(Actor actor, String appointmentId) {
        Visit visit = visit(actor, appointmentId);
        Review r = store.byAppointment(appointmentId).orElse(null);
        var createdAt = r == null ? null : r.createdAt();
        return new MyReview(r == null ? null : r.stars(), r == null ? null : r.comment(), ReviewWindow.isOpen(visit.completedAt(), createdAt, clock.instant()),
            ReviewWindow.closesAt(visit.completedAt(), createdAt));
    }

    @Override
    public MyReview write(Actor actor, String appointmentId, int stars, String comment) {
        new Checks().that(stars >= 1 && stars <= 5, "stars", "Chọn từ 1 đến 5 sao.").optional(comment, "comment", "Nhận xét", 500).done();
        return tx.call(() -> {
            Visit visit = visit(actor, appointmentId);
            Review r = store.byAppointment(appointmentId).orElse(null);
            if (!ReviewWindow.isOpen(visit.completedAt(), r == null ? null : r.createdAt(), clock.instant())) {
                throw BusinessException.conflict("REVIEW_CLOSED", r == null ? "Chỉ đánh giá được trong 30 ngày sau khi khám." : "Chỉ sửa được đánh giá trong 24 giờ sau khi gửi.");
            }
            if (r != null) store.update(r.id(), stars, Text.cleanOrNull(comment), clock.instant());
            else if (!store.insert(Ids.next(), appointmentId, visit.doctorId(), stars, Text.cleanOrNull(comment), clock.instant())) {
                throw BusinessException.conflict("REVIEW_EXISTS", "Ca khám này vừa được đánh giá. Tải lại trang để xem.");
            }
            return mine(actor, appointmentId);
        });
    }

    @Override
    public Page<PublicReview> ofDoctor(String doctorId, int page, int size) {
        Page<ReviewStore.Shown> p = store.ofDoctor(doctorId, Math.max(0, page), Page.clampSize(size));
        return new Page<>(p.items().stream().map(s -> new PublicReview(Text.shortName(s.fullName()), s.stars(), s.comment(), s.createdAt())).toList(), p.page(), p.size(), p.total());
    }

    @Override
    public Page<AdminReview> all(Actor actor, Integer stars, int page, int size) {
        actor.must(Role.ADMIN);
        return store.all(stars, Math.max(0, page), Page.clampSize(size));
    }

    @Override
    public void hide(Actor actor, String id, String rawReason) {
        actor.must(Role.ADMIN);
        String reason = Text.cleanOrNull(rawReason);
        new Checks().optional(reason, "reason", "Lý do", 300).that(rawReason == null || reason != null, "reason", "Ghi lý do ẩn đánh giá.").done();
        tx.run(() -> {
            if (!store.hide(id, reason)) throw BusinessException.notFound("đánh giá");
            audit.record(actor, reason == null ? "REVIEW_SHOWN" : "REVIEW_HIDDEN", "review", id, reason == null ? Map.of() : Map.of("reason", reason));
        });
    }

    private Visit visit(Actor actor, String appointmentId) {
        actor.must(Role.PATIENT);
        if (!appointments.ownedBy(appointmentId, actor.userId())) throw BusinessException.notFound("lịch hẹn");
        return store.completedVisit(appointmentId).orElseThrow(() -> BusinessException.conflict("NOT_COMPLETED", "Chỉ đánh giá được ca đã khám xong."));
    }
}
