package vn.songtu.clinic.bootstrap;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.shared.Role;

class AssistantHttpIT extends HttpIT {

    private static Map<String, Object> says(String text) { return Map.of("messages", List.of(Map.of("mine", true, "text", text))); }

    @Test
    @DisplayName("TL-01, TL-05: khách chưa đăng nhập hỏi được; không cấu hình khóa thì vẫn trả lời bằng bộ quy tắc")
    void openToEveryone() {
        var r = post("/assistant/chat", null, says("Phòng khám mở cửa mấy giờ?"));
        assertEquals(200, r.getStatusCode().value());
        assertEquals("RULES", r.getBody().get("source").asText());
        assertEquals("LOGIN", post("/assistant/chat", null, says("Lịch hẹn của tôi")).getBody().at("/cards/0/kind").asText());
        assertEquals(200, post("/assistant/chat", tokenFor(Role.PATIENT), says("Lịch hẹn của tôi")).getStatusCode().value());
        assertEquals(422, post("/assistant/chat", null, Map.of()).getStatusCode().value());
    }

    @Test
    @DisplayName("TK-04, TL-05: chỉ chủ phòng khám thử được kết nối AI")
    void onlyOwnerChecks() {
        assertEquals(401, post("/admin/assistant/check", null, null).getStatusCode().value());
        assertEquals(403, post("/admin/assistant/check", tokenFor(Role.RECEPTIONIST), null).getStatusCode().value());
        assertEquals(200, post("/admin/assistant/check", tokenFor(Role.ADMIN), null).getStatusCode().value());
    }
}
