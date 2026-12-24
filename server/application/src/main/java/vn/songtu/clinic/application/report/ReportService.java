package vn.songtu.clinic.application.report;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import vn.songtu.clinic.application.report.in.ReportUseCases;
import vn.songtu.clinic.application.report.out.ReportStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.report.Grouping;
import vn.songtu.clinic.domain.shared.Checks;

public final class ReportService implements ReportUseCases {

    private final ReportStore store;

    public ReportService(ReportStore store) { this.store = store; }

    @Override
    public VisitReport visits(Actor actor, LocalDate from, LocalDate to, Grouping by) {
        actor.must(Role.ADMIN, Role.DOCTOR);
        range(from, to);
        Map<LocalDate, Visits> periods = new LinkedHashMap<>();
        by.between(from, to).forEach(d -> periods.put(d, new Visits(d, null, 0, 0, 0, 0, 0, 0)));
        Map<String, Visits> doctors = new TreeMap<>();
        Visits sum = new Visits(null, null, 0, 0, 0, 0, 0, 0);
        for (Visits v : store.visits(from, to, actor.role() == Role.DOCTOR ? actor.userId() : null)) {
            sum = sum.plus(v);
            periods.computeIfPresent(by.startOf(v.from()), (d, x) -> x.plus(v));
            doctors.merge(v.name(), new Visits(null, v.name(), 0, 0, 0, 0, 0, 0).plus(v), Visits::plus);
        }
        long cancelled = sum.cancelledByPatient() + sum.cancelledByClinic();
        return new VisitReport(sum, percent(cancelled, sum.total()), percent(sum.noShow(), sum.total() - cancelled), new ArrayList<>(periods.values()), new ArrayList<>(doctors.values()));
    }

    @Override
    public RevenueReport revenue(Actor actor, LocalDate from, LocalDate to, Grouping by) {
        actor.must(Role.ADMIN);
        range(from, to);
        Map<LocalDate, Revenue> periods = new LinkedHashMap<>();
        by.between(from, to).forEach(d -> periods.put(d, new Revenue(d, null, 0, 0, 0, 0)));
        Map<String, Revenue> doctors = new TreeMap<>();
        Revenue sum = new Revenue(null, null, 0, 0, 0, 0);
        for (Revenue r : store.revenueByDoctor(from, to)) {
            sum = sum.plus(r);
            periods.computeIfPresent(by.startOf(r.from()), (d, x) -> x.plus(r));
            doctors.merge(r.name(), new Revenue(null, r.name(), 0, 0, 0, 0).plus(r), Revenue::plus);
        }
        return new RevenueReport(sum, store.discounted(from, to), store.unpaid(), new ArrayList<>(periods.values()), new ArrayList<>(doctors.values()), store.revenueByService(from, to));
    }

    @Override
    public Page<AuditEntry> auditLog(Actor actor, AuditFilter filter, int page, int size) {
        actor.must(Role.ADMIN);
        return store.auditLog(filter, Math.max(0, page), Page.clampSize(size));
    }

    private static void range(LocalDate from, LocalDate to) {
        new Checks().that(!to.isBefore(from), "to", "Ngày cuối phải sau ngày đầu.").that(!to.isAfter(from.plusYears(1)), "to", "Xem tối đa một năm mỗi lần.").done();
    }

    /** Phần trăm, một chữ số thập phân. */
    private static double percent(long part, long whole) { return whole == 0 ? 0 : Math.round(1000.0 * part / whole) / 10.0; }
}
