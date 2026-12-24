package vn.songtu.clinic.application.report.in;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.report.Grouping;

/** QT-A3, QT-A4. */
public interface ReportUseCases {

    /** @param from ngày đầu kỳ, hoặc null ở dòng tổng và dòng theo bác sĩ */
    record Visits(LocalDate from, String name, long total, long completed, long cancelledByPatient, long cancelledByClinic, long noShow, long walkIn) {

        public Visits plus(Visits o) {
            return new Visits(from, name, total + o.total, completed + o.completed, cancelledByPatient + o.cancelledByPatient, cancelledByClinic + o.cancelledByClinic,
                noShow + o.noShow, walkIn + o.walkIn);
        }
    }

    /** @param cancelRate lịch đã hủy trên tổng, phần trăm
     *  @param noShowRate vắng mặt trên các lịch không hủy, phần trăm */
    record VisitReport(Visits sum, double cancelRate, double noShowRate, List<Visits> periods, List<Visits> doctors) { }

    record Revenue(LocalDate from, String name, long cash, long transfer, long refunded, long net) {

        public Revenue plus(Revenue o) { return new Revenue(from, name, cash + o.cash, transfer + o.transfer, refunded + o.refunded, net + o.net); }
    }

    /** @param discounted tiền giảm trên các phiếu chốt trong kỳ
     *  @param unpaid tiền còn nợ của mọi phiếu, tính đến lúc xem */
    record RevenueReport(Revenue sum, long discounted, long unpaid, List<Revenue> periods, List<Revenue> doctors, List<Revenue> services) { }

    record AuditFilter(LocalDate from, LocalDate to, String action, String entity, String entityId, String actor) { }

    record AuditEntry(String id, Instant at, String actorName, Role actorRole, String action, String entity, String entityId, String detail, String ip) { }

    /** Chủ phòng khám xem tất cả; bác sĩ chỉ thấy lượt khám của mình. Tính theo ngày hẹn. */
    VisitReport visits(Actor actor, LocalDate from, LocalDate to, Grouping by);

    /** Tính theo lúc thu hoặc hoàn tiền, nên khớp với ca thu ngân. */
    RevenueReport revenue(Actor actor, LocalDate from, LocalDate to, Grouping by);

    Page<AuditEntry> auditLog(Actor actor, AuditFilter filter, int page, int size);
}
