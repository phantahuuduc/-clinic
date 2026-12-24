package vn.songtu.clinic.bootstrap;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.songtu.clinic.application.catalog.CatalogService;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases;
import vn.songtu.clinic.application.catalog.out.CatalogStore;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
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
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.application.schedule.ScheduleService;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.Counters;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.application.shared.out.UnitOfWork;

/** Nơi duy nhất ráp ca sử dụng với bộ chuyển. */
@Configuration
class UseCaseConfig {

    @Bean
    OneTimeCodes oneTimeCodes(CodeStore store, RateLimiter limiter, UnitOfWork tx, Clock clock) { return new OneTimeCodes(store, limiter, tx, clock); }

    @Bean
    PatientService patientService(PatientStore store, FieldCipher cipher, SettingsStore settings, OneTimeCodes codes, Counters counters,
                                  AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new PatientService(store, id -> false, cipher, settings, codes, counters, audit, tx, clock);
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
    ScheduleUseCases scheduleUseCases(ShiftStore shifts, CatalogStore catalog, SettingsStore settings, AuditTrail audit, UnitOfWork tx, Clock clock) {
        return new ScheduleService(shifts, (shift, from) -> 0, catalog, settings, audit, tx, clock);
    }

    @Bean
    MailDispatcher mailDispatcher(Outbox outbox, MailSender sender, UnitOfWork tx, Clock clock) {
        return new MailDispatcher(outbox, sender, (type, ref) -> { }, tx, clock);
    }
}
