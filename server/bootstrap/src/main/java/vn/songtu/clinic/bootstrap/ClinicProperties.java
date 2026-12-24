package vn.songtu.clinic.bootstrap;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Biến môi trường của hệ thống. Bí mật không có giá trị mặc định: thiếu thì không khởi động.
 *  @param demo tạo dữ liệu mẫu, đồng hồ mô phỏng và không gửi thư thật */
@ConfigurationProperties("clinic")
public record ClinicProperties(String webUrl, String jwtSecret, String fieldKey, int bcryptCost, Admin admin, Mail mail, String filesDir, boolean jobs, boolean demo, Assistant assistant) {

    public record Admin(String email, String password, String name) { }

    /** Trợ lý trò chuyện. @param key khóa Gemini, trống thì trợ lý chỉ dùng bộ quy tắc
     *  @param models thử lần lượt từ trái sang @param dailyLimit số câu tối đa mỗi ngày gửi tới AI */
    public record Assistant(String key, String baseUrl, List<String> models, int dailyLimit) { }

    /** @param mode smtp hoặc log */
    public record Mail(String mode, String from) { }
}
