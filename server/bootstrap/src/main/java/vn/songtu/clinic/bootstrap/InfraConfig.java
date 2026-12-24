package vn.songtu.clinic.bootstrap;

import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import vn.songtu.clinic.application.assistant.out.ChatModel;
import vn.songtu.clinic.application.billing.out.ReceiptPrinter;
import vn.songtu.clinic.application.clinical.out.FileStore;
import vn.songtu.clinic.application.clinical.out.LinkSigner;
import vn.songtu.clinic.application.clinical.out.PrescriptionPrinter;
import vn.songtu.clinic.application.identity.out.AccessTokens;
import vn.songtu.clinic.application.identity.out.PasswordHasher;
import vn.songtu.clinic.application.notification.out.MailSender;
import vn.songtu.clinic.application.patient.out.FieldCipher;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.infra.AesFieldCipher;
import vn.songtu.clinic.infra.BcryptPasswordHasher;
import vn.songtu.clinic.infra.DiskFileStore;
import vn.songtu.clinic.infra.GeminiChatModel;
import vn.songtu.clinic.infra.HmacLinkSigner;
import vn.songtu.clinic.infra.JwtAccessTokens;
import vn.songtu.clinic.infra.LogMailSender;
import vn.songtu.clinic.infra.MemoryRateLimiter;
import vn.songtu.clinic.infra.PdfPrescriptionPrinter;
import vn.songtu.clinic.infra.PdfReceiptPrinter;
import vn.songtu.clinic.infra.SmtpMailSender;

@Configuration
@EnableConfigurationProperties(ClinicProperties.class)
class InfraConfig {

    @Bean
    Clock clock(ClinicProperties p) { return p.demo() ? new DemoClock() : Clock.systemUTC(); }

    @Bean
    FieldCipher fieldCipher(ClinicProperties p) { return new AesFieldCipher(p.fieldKey()); }

    @Bean
    AccessTokens accessTokens(ClinicProperties p, Clock clock) { return new JwtAccessTokens(p.jwtSecret(), clock); }

    @Bean
    PasswordHasher passwordHasher(ClinicProperties p) { return new BcryptPasswordHasher(p.bcryptCost()); }

    @Bean
    LinkSigner linkSigner(ClinicProperties p) { return new HmacLinkSigner(p.jwtSecret()); }

    @Bean
    FileStore fileStore(ClinicProperties p) { return new DiskFileStore(Path.of(p.filesDir())); }

    @Bean
    PrescriptionPrinter prescriptionPrinter() { return new PdfPrescriptionPrinter(); }

    @Bean
    ReceiptPrinter receiptPrinter() { return new PdfReceiptPrinter(); }

    @Bean
    RateLimiter rateLimiter(Clock clock) { return new MemoryRateLimiter(clock); }

    @Bean
    ChatModels chatModels(ClinicProperties p) {
        ClinicProperties.Assistant a = p.assistant();
        return new ChatModels(a.key() == null || a.key().isBlank() ? List.of() : a.models().stream().<ChatModel>map(m -> new GeminiChatModel(a.baseUrl(), a.key().strip(), m.strip())).toList());
    }

    /** Bọc danh sách lại để Spring không tự gom mọi bean cùng kiểu. */
    record ChatModels(List<ChatModel> all) { }

    @Bean
    MailSender clinicMail(ClinicProperties p, ObjectProvider<JavaMailSender> smtp) {
        return p.demo() || "log".equals(p.mail().mode()) ? new LogMailSender() : new SmtpMailSender(smtp.getObject(), p.mail().from());
    }
}
