package vn.songtu.clinic.bootstrap;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.songtu.clinic.application.assistant.AssistantService;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases;
import vn.songtu.clinic.application.billing.BillingService;
import vn.songtu.clinic.application.billing.out.InvoiceStore;
import vn.songtu.clinic.application.billing.out.ReceiptPrinter;
import vn.songtu.clinic.application.booking.BookingMails;
import vn.songtu.clinic.application.booking.BookingService;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.booking.out.FollowUpLinks;
import vn.songtu.clinic.application.booking.out.IdempotencyStore;
import vn.songtu.clinic.application.catalog.CatalogService;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.clinical.ClinicalService;
import vn.songtu.clinic.application.clinical.out.EncounterStore;
import vn.songtu.clinic.application.clinical.out.FileStore;
import vn.songtu.clinic.application.clinical.out.LinkSigner;
import vn.songtu.clinic.application.clinical.out.PrescriptionPrinter;
import vn.songtu.clinic.application.identity.AccountService;
import vn.songtu.clinic.application.identity.OneTimeCodes;
import vn.songtu.clinic.application.identity.out.AccessTokens;
import vn.songtu.clinic.application.identity.out.CodeStore;
import vn.songtu.clinic.application.identity.out.PasswordHasher;
import vn.songtu.clinic.application.identity.out.RefreshTokenStore;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.notification.MailDispatcher;
import vn.songtu.clinic.application.notification.out.MailSender;
import vn.songtu.clinic.application.notification.out.Outbox;
import vn.songtu.clinic.application.patient.PatientService;
import vn.songtu.clinic.application.patient.out.FieldCipher;
import vn.songtu.clinic.application.patient.out.PatientActivity;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.application.reception.ReceptionService;
import vn.songtu.clinic.application.reception.out.TicketStore;
import vn.songtu.clinic.application.report.ReportService;
import vn.songtu.clinic.application.report.in.ReportUseCases;
import vn.songtu.clinic.application.report.out.ReportStore;
import vn.songtu.clinic.application.review.ReviewService;
import vn.songtu.clinic.application.review.in.ReviewUseCases;
import vn.songtu.clinic.application.review.out.ReviewStore;
import vn.songtu.clinic.application.schedule.ScheduleService;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases;
import vn.songtu.clinic.application.schedule.out.ShiftAppointments;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.Counters;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.application.visit.VisitListener;

/** Nơi duy nhất ráp ca sử dụng với bộ chuyển. */
@Configuration
class UseCaseConfig {

    @Bean
    OneTimeCodes oneTimeCodes(CodeStore store, RateLimiter limiter, UnitOfWork tx, Clock clock) { return new OneTimeCodes(store, limiter, tx, clock); }

    @Bean
    PatientService patientService(PatientStore store, PatientActivity activity, FieldCipher cipher, SettingsStore settings, OneTimeCodes codes, Counters counters,
                                  AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new PatientService(store, activity, cipher, settings, codes, counters, audit, tx, clock);
    }

    @Bean
    AccountService accountService(UserStore users, RefreshTokenStore refresh, OneTimeCodes codes, PasswordHasher hasher, AccessTokens tokens,
                                  PatientService patients, SettingsStore settings, Outbox outbox, RateLimiter limiter, AuditTrail audit,
                                  UnitOfWork tx, Clock clock, ClinicProperties p) {
        return new AccountService(users, refresh, codes, hasher, tokens, patients, settings, outbox, limiter, audit, tx, clock, p.webUrl());
    }

    @Bean
    CatalogUseCases catalogUseCases(CatalogStore store, UserStore users, AccountService accounts, ShiftStore shifts, SettingsStore settings,
                                    AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new CatalogService(store, users, accounts, shifts, settings, audit, tx, clock);
    }

    @Bean
    ScheduleUseCases scheduleUseCases(ShiftStore shifts, ShiftAppointments appointments, CatalogStore catalog, SettingsStore settings, AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new ScheduleService(shifts, appointments, catalog, settings, audit, tx, clock);
    }

    @Bean
    BookingMails bookingMails(Outbox outbox, AppointmentStore appointments, PatientStore patients, UserStore users, SettingsStore settings, Clock clock) {
        return new BookingMails(outbox, appointments, patients, users, settings, clock);
    }

    @Bean
    BookingService bookingService(AppointmentStore store, IdempotencyStore keys, PatientStore patients, CatalogStore catalog, ShiftStore shifts,
                                  SettingsStore settings, ScheduleUseCases schedule, BookingMails mails, ReceptionService reception, FollowUpLinks followUps, RateLimiter limiter, AuditTrail audit,
                                  UnitOfWork tx, Clock clock) {
        return new BookingService(store, keys, patients, catalog, shifts, settings, schedule::availability, mails, reception::position, followUps, limiter, audit, tx, clock);
    }

    @Bean
    ReceptionService receptionService(TicketStore tickets, AppointmentStore appointments, IdempotencyStore keys, PatientStore patients, PatientService patientService,
                                      CatalogStore catalog, ShiftStore shifts, SettingsStore settings, ClinicalService clinical, BillingService billing, AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new ReceptionService(tickets, appointments, keys, patients, patientService, catalog, shifts, settings, billing,
            VisitListener.all(clinical, billing), audit, tx, clock);
    }

    @Bean
    BillingService billingService(InvoiceStore store, AppointmentStore appointments, EncounterStore encounters, IdempotencyStore keys, SettingsStore settings,
                                  ReceiptPrinter printer, Counters counters, AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new BillingService(store, appointments, encounters, keys, settings, printer, counters, audit, tx, clock);
    }

    @Bean
    ReviewUseCases reviewUseCases(ReviewStore store, AppointmentStore appointments, AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new ReviewService(store, appointments, audit, tx, clock);
    }

    @Bean
    ReportUseCases reportUseCases(ReportStore store) { return new ReportService(store); }

    @Bean
    ClinicalService clinicalService(EncounterStore store, AppointmentStore appointments, TicketStore tickets, PatientStore patients, PatientService patientService,
                                    CatalogStore catalog, UserStore users, SettingsStore settings, FileStore files, LinkSigner signer, PrescriptionPrinter printer,
                                    FieldCipher cipher, Outbox outbox, FollowUpLinks followUps, BillingService billing, Counters counters, AuditTrail audit, UnitOfWork tx, Clock clock,
                                    ClinicProperties p) {
        return new ClinicalService(store, appointments, tickets, patients, patientService, catalog, users, settings, files, signer, printer, cipher, outbox, followUps,
            billing, counters, audit, tx, clock, p.webUrl());
    }

    @Bean
    AssistantUseCases assistantUseCases(CatalogUseCases catalog, ScheduleUseCases schedule, BookingService booking, PatientService patients, ClinicalService clinical, ReceptionService reception,
                                        ReportUseCases reports, SettingsStore settings, InfraConfig.ChatModels models, RateLimiter limiter, ClinicProperties p, Clock clock) {
        return new AssistantService(catalog, schedule, booking, patients, clinical, reception, reports, settings, models.all(), limiter, p.assistant().dailyLimit(), clock);
    }

    @Bean
    MailDispatcher mailDispatcher(Outbox outbox, MailSender sender, BookingService booking, UnitOfWork tx, Clock clock) {
        return new MailDispatcher(outbox, sender, booking::undeliverable, tx, clock);
    }
}
