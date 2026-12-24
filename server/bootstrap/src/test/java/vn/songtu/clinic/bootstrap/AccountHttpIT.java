package vn.songtu.clinic.bootstrap;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import vn.songtu.clinic.application.shared.Role;

class AccountHttpIT extends HttpIT {

    @Test
    @DisplayName("Đăng nhập trả access token, còn token làm mới chỉ nằm trong cookie HttpOnly")
    void sessionCookie() {
        tokenFor(Role.PATIENT);
        String email = jdbc.sql("SELECT email FROM users ORDER BY id DESC LIMIT 1").query(String.class).single();
        var login = post("/auth/login", null, Map.of("login", email, "password", PASSWORD));
        assertEquals(200, login.getStatusCode().value());
        String cookie = login.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertTrue(cookie.contains("HttpOnly") && cookie.contains("Secure") && cookie.contains("SameSite=Strict"), cookie);
        assertFalse(login.getBody().toString().contains("refresh"));
        assertEquals(200, get("/account", login.getBody().get("accessToken").asText()).getStatusCode().value());

        var renewed = call(HttpMethod.POST, "/auth/refresh", null, null, HttpHeaders.COOKIE, cookie.split(";")[0]);
        assertEquals(200, renewed.getStatusCode().value());
        assertEquals(401, call(HttpMethod.POST, "/auth/refresh", null, null).getStatusCode().value());
    }

    @Test
    @DisplayName("TK-04: chưa đăng nhập 401, sai vai trò 403, lỗi có mã ổn định")
    void roles() {
        var anonymous = get("/me/patients", null);
        assertEquals(401, anonymous.getStatusCode().value());
        assertEquals("SESSION_EXPIRED", anonymous.getBody().get("code").asText());
        var wrongRole = get("/me/patients", tokenFor(Role.DOCTOR));
        assertEquals(403, wrongRole.getStatusCode().value());
        assertEquals("FORBIDDEN", wrongRole.getBody().get("code").asText());
        assertEquals(200, get("/me/patients", tokenFor(Role.PATIENT)).getStatusCode().value());
        assertEquals(403, get("/desk/patients?q=0905550118", tokenFor(Role.PATIENT)).getStatusCode().value());
        assertEquals(401, get("/me/patients", "rac").getStatusCode().value());
    }

    @Test
    @DisplayName("Dữ liệu hỏng trả 400 hoặc 422, không lộ chi tiết máy chủ")
    void badInput() {
        String token = tokenFor(Role.PATIENT);
        assertEquals(400, call(HttpMethod.POST, "/me/patients", token, "{hong").getStatusCode().value());
        var invalid = post("/me/patients", token, Map.of("relation", "CHILD", "form", Map.of("fullName", "")));
        assertEquals(422, invalid.getStatusCode().value());
        assertTrue(invalid.getBody().get("fields").has("dob"));
        assertEquals(400, post("/me/patients", token, Map.of("relation", "KHONG_CO")).getStatusCode().value());
    }

    @Test
    void registerAnswersAccepted() {
        var r = post("/auth/register", null, Map.of("email", "moi@khach.test", "phone", "0912000111", "password", PASSWORD, "fullName", "Lê Mới",
            "dob", "1995-01-01", "gender", "MALE", "consent", true));
        assertEquals(202, r.getStatusCode().value(), String.valueOf(r.getBody()));
        assertEquals(202, post("/auth/password/forgot", null, Map.of("email", "khong-co@khach.test")).getStatusCode().value());
    }
}
