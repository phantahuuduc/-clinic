package vn.songtu.clinic.bootstrap;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class StartupIT {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) { TestDatabase.register(registry); }

    @Autowired TestRestTemplate http;
    @Autowired JdbcClient jdbc;

    @Test
    void healthIsPublicAndUp() {
        var answer = http.getForEntity("/actuator/health", String.class);
        assertEquals(HttpStatus.OK, answer.getStatusCode());
        assertTrue(answer.getBody().contains("UP"));
    }

    @Test
    void unknownPathsAreClosed() {
        assertTrue(http.getForEntity("/api/v1/bat-ky", String.class).getStatusCode().is4xxClientError());
    }

    @Test
    @DisplayName("QT-A4: nhật ký không sửa, không xóa được")
    void auditLogIsAppendOnly() {
        jdbc.sql("INSERT INTO audit_logs (id, at, action, entity) VALUES (:id, UTC_TIMESTAMP(3), 'TEST', 'x')")
            .param("id", vn.songtu.clinic.domain.shared.Ids.next()).update();
        assertThrows(DataAccessException.class, () -> jdbc.sql("UPDATE audit_logs SET action = 'y'").update());
        assertThrows(DataAccessException.class, () -> jdbc.sql("DELETE FROM audit_logs").update());
    }
}
