package vn.songtu.clinic.bootstrap;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import vn.songtu.clinic.application.billing.out.InvoiceStore;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.identity.out.CodeStore;
import vn.songtu.clinic.application.identity.out.RefreshTokenStore;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.notification.out.Outbox;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.application.reception.out.TicketStore;
import vn.songtu.clinic.application.report.out.ReportStore;
import vn.songtu.clinic.application.review.out.ReviewStore;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.persistence.Db;
import vn.songtu.clinic.persistence.JdbcAppointments;
import vn.songtu.clinic.persistence.JdbcCatalog;
import vn.songtu.clinic.persistence.JdbcEncounters;
import vn.songtu.clinic.persistence.JdbcIdentity;
import vn.songtu.clinic.persistence.JdbcInvoices;
import vn.songtu.clinic.persistence.JdbcOutbox;
import vn.songtu.clinic.persistence.JdbcPatients;
import vn.songtu.clinic.persistence.JdbcReports;
import vn.songtu.clinic.persistence.JdbcReviews;
import vn.songtu.clinic.persistence.JdbcShared;
import vn.songtu.clinic.persistence.JdbcShifts;
import vn.songtu.clinic.persistence.JdbcTickets;
import vn.songtu.clinic.persistence.JdbcUnitOfWork;

@Configuration
class PersistenceConfig {

    @Bean
    Db db(JdbcClient jdbc) { return new Db(jdbc); }

    @Bean
    UnitOfWork unitOfWork(PlatformTransactionManager manager) { return new JdbcUnitOfWork(manager); }

    /** Nhật ký, bộ đếm, cấu hình. */
    @Bean
    JdbcShared shared(Db db, Clock clock) { return new JdbcShared(db, clock); }

    @Bean
    UserStore users(Db db) { return new JdbcIdentity.Users(db); }

    @Bean
    RefreshTokenStore refreshTokens(Db db) { return new JdbcIdentity.RefreshTokens(db); }

    @Bean
    CodeStore codes(Db db) { return new JdbcIdentity.Codes(db); }

    @Bean
    PatientStore patients(Db db) { return new JdbcPatients(db); }

    @Bean
    CatalogStore catalog(Db db) { return new JdbcCatalog(db); }

    @Bean
    ShiftStore shifts(Db db) { return new JdbcShifts(db); }

    /** Lịch hẹn, khóa chống lặp, và câu trả lời cho ca trực, hồ sơ. */
    @Bean
    JdbcAppointments appointments(Db db) { return new JdbcAppointments(db); }

    @Bean
    TicketStore tickets(Db db) { return new JdbcTickets(db); }

    /** Phiếu khám và đề nghị tái khám. */
    @Bean
    JdbcEncounters encounters(Db db) { return new JdbcEncounters(db); }

    @Bean
    InvoiceStore invoices(Db db) { return new JdbcInvoices(db); }

    @Bean
    ReviewStore reviews(Db db) { return new JdbcReviews(db); }

    @Bean
    ReportStore reports(Db db) { return new JdbcReports(db); }

    @Bean
    Outbox outbox(Db db) { return new JdbcOutbox(db); }
}
