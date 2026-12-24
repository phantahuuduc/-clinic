package vn.songtu.clinic.bootstrap;

import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import vn.songtu.clinic.application.identity.out.AccessTokens;
import vn.songtu.clinic.application.identity.out.PasswordHasher;
import vn.songtu.clinic.application.notification.out.MailSender;
import vn.songtu.clinic.application.patient.out.FieldCipher;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.infra.AesFieldCipher;
import vn.songtu.clinic.infra.BcryptPasswordHasher;
import vn.songtu.clinic.infra.JwtAccessTokens;
import vn.songtu.clinic.infra.LogMailSender;
import vn.songtu.clinic.infra.MemoryRateLimiter;
import vn.songtu.clinic.infra.SmtpMailSender;

@Configuration
@EnableConfigurationProperties(ClinicProperties.class)
class InfraConfig {

    @Bean
    Clock clock() { return Clock.systemUTC(); }

    @Bean
    FieldCipher fieldCipher(ClinicProperties p) { return new AesFieldCipher(p.fieldKey()); }

    @Bean
    AccessTokens accessTokens(ClinicProperties p, Clock clock) { return new JwtAccessTokens(p.jwtSecret(), clock); }

    @Bean
    PasswordHasher passwordHasher(ClinicProperties p) { return new BcryptPasswordHasher(p.bcryptCost()); }

    @Bean
    RateLimiter rateLimiter(Clock clock) { return new MemoryRateLimiter(clock); }

    @Bean
    MailSender mailSender(ClinicProperties p, ObjectProvider<JavaMailSender> smtp) {
        return "log".equals(p.mail().mode()) ? new LogMailSender() : new SmtpMailSender(smtp.getObject(), p.mail().from());
    }
}
