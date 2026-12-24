package vn.songtu.clinic.bootstrap;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Biến môi trường của hệ thống. Bí mật không có giá trị mặc định: thiếu thì không khởi động.
 *  @param demo tạo dữ liệu mẫu, đồng hồ mô phỏng và không gửi thư thật */
@ConfigurationProperties("clinic")
public record ClinicProperties(String webUrl, String jwtSecret, String fieldKey, int bcryptCost, Admin admin, Mail mail, String filesDir, boolean jobs, boolean demo) {

    public record Admin(String email, String password, String name) { }

    /** @param mode smtp hoặc log */
    public record Mail(String mode, String from) { }
}
