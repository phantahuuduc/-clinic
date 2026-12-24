package vn.songtu.clinic.web;

import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.report.in.ReportUseCases;
import vn.songtu.clinic.application.report.in.ReportUseCases.*;
import vn.songtu.clinic.application.review.in.ReviewUseCases;
import vn.songtu.clinic.application.review.in.ReviewUseCases.*;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.report.Grouping;

/** Đánh giá, báo cáo và nhật ký. */
@RestController
@RequestMapping("/api/v1")
public class ReportController {

    record ReviewBody(int stars, String comment) { }
    record HideBody(String reason) { }

    private final ReviewUseCases reviews;
    private final ReportUseCases reports;

    public ReportController(ReviewUseCases reviews, ReportUseCases reports) {
        this.reviews = reviews;
        this.reports = reports;
    }

    @GetMapping("/doctors/{id}/reviews")
    public Page<PublicReview> ofDoctor(@PathVariable("id") String id, @RequestParam(value = "page", defaultValue = "0") int page, @RequestParam(value = "size", defaultValue = "10") int size) {
        return reviews.ofDoctor(id, page, size);
    }

    @GetMapping("/me/appointments/{id}/review")
    public MyReview mine(Actor actor, @PathVariable("id") String id) { return reviews.mine(actor, id); }

    @PutMapping("/me/appointments/{id}/review")
    public MyReview write(Actor actor, @PathVariable("id") String id, @RequestBody ReviewBody body) { return reviews.write(actor, id, body.stars(), body.comment()); }

    @GetMapping("/admin/reviews")
    public Page<AdminReview> all(Actor actor, @RequestParam(value = "stars", required = false) Integer stars, @RequestParam(value = "page", defaultValue = "0") int page,
                                 @RequestParam(value = "size", defaultValue = "50") int size) {
        return reviews.all(actor, stars, page, size);
    }

    @PutMapping("/admin/reviews/{id}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(Actor actor, @PathVariable("id") String id, @RequestBody HideBody body) { reviews.hide(actor, id, body.reason()); }

    @GetMapping({"/admin/reports/visits", "/doctor/reports/visits"})
    public VisitReport visits(Actor actor, @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to, @RequestParam(value = "by", defaultValue = "DAY") Grouping by) {
        return reports.visits(actor, from, to, by);
    }

    @GetMapping("/admin/reports/revenue")
    public RevenueReport revenue(Actor actor, @RequestParam("from") LocalDate from, @RequestParam("to") LocalDate to, @RequestParam(value = "by", defaultValue = "DAY") Grouping by) {
        return reports.revenue(actor, from, to, by);
    }

    @GetMapping("/admin/audit-logs")
    public Page<AuditEntry> auditLog(Actor actor, @RequestParam(value = "from", required = false) LocalDate from, @RequestParam(value = "to", required = false) LocalDate to,
                                     @RequestParam(value = "action", required = false) String action, @RequestParam(value = "entity", required = false) String entity,
                                     @RequestParam(value = "entityId", required = false) String entityId, @RequestParam(value = "actor", required = false) String who,
                                     @RequestParam(value = "page", defaultValue = "0") int page, @RequestParam(value = "size", defaultValue = "50") int size) {
        return reports.auditLog(actor, new AuditFilter(from, to, action, entity, entityId, who), page, size);
    }
}
