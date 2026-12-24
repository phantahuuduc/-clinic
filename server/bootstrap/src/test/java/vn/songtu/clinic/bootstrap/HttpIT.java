package vn.songtu.clinic.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.identity.out.PasswordHasher;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.shared.Ids;

/** Máy chủ chạy thật trên một cổng ngẫu nhiên, gọi qua HTTP như trình duyệt. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
    "clinic.jwt-secret=mot-bi-mat-chi-dung-trong-kiem-thu-0123456789", "clinic.field-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
    "clinic.bcrypt-cost=4", "clinic.jobs=false", "clinic.mail.mode=log"})
abstract class HttpIT {

    static final String PASSWORD = "matkhau1";

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) { TestDatabase.register(registry); }

    @Autowired TestRestTemplate http;
    @Autowired JdbcClient jdbc;
    @Autowired UserStore users;
    @Autowired PasswordHasher hasher;

    /** Tạo tài khoản và trả về access token. Đăng nhập nhiều lần trong một phút sẽ chạm giới hạn, nên mỗi vai chỉ đăng nhập một lần. */
    String tokenFor(Role role) {
        String id = Ids.next();
        String email = id.toLowerCase() + "@songtu.test";
        users.insert(new User(id, email, null, hasher.hash(PASSWORD), "Người thử", role, User.Status.ACTIVE, 0, null, null, 0), java.time.Instant.now());
        return tokens.issue(new vn.songtu.clinic.application.identity.out.AccessTokens.Claims(id, 0), java.time.Instant.now().plusSeconds(600));
    }

    @Autowired vn.songtu.clinic.application.identity.out.AccessTokens tokens;

    ResponseEntity<JsonNode> call(HttpMethod method, String path, String token, Object body, String... headers) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) h.setBearerAuth(token);
        for (int i = 0; i < headers.length; i += 2) h.add(headers[i], headers[i + 1]);
        return http.exchange("/api/v1" + path, method, new HttpEntity<>(body, h), JsonNode.class);
    }

    ResponseEntity<JsonNode> get(String path, String token) { return call(HttpMethod.GET, path, token, null); }

    ResponseEntity<JsonNode> post(String path, String token, Object body) { return call(HttpMethod.POST, path, token, body == null ? Map.of() : body); }
}
