package vn.songtu.clinic.application.report.out;

import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.report.in.ReportUseCases.AuditEntry;
import vn.songtu.clinic.application.report.in.ReportUseCases.AuditFilter;
import vn.songtu.clinic.application.report.in.ReportUseCases.Revenue;
import vn.songtu.clinic.application.report.in.ReportUseCases.Visits;
import vn.songtu.clinic.application.shared.Page;

public interface ReportStore {

    /** Một dòng mỗi ngày mỗi bác sĩ. @param doctorUserId null để lấy tất cả */
    List<Visits> visits(LocalDate from, LocalDate to, String doctorUserId);

    /** Một dòng mỗi ngày mỗi bác sĩ. */
    List<Revenue> revenueByDoctor(LocalDate from, LocalDate to);

    /** Một dòng mỗi dịch vụ đã đặt. */
    List<Revenue> revenueByService(LocalDate from, LocalDate to);

    long discounted(LocalDate from, LocalDate to);

    long unpaid();

    Page<AuditEntry> auditLog(AuditFilter filter, int page, int size);
}
