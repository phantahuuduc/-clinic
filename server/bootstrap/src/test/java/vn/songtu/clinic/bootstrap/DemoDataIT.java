package vn.songtu.clinic.bootstrap;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Dữ liệu mẫu phải tạo được trên máy chủ thật, vì buổi trình bày dựa vào nó. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
    "clinic.jwt-secret=mot-bi-mat-chi-dung-trong-kiem-thu-0123456789", "clinic.field-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
    "clinic.bcrypt-cost=4", "clinic.jobs=false", "clinic.demo=true"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext
class DemoDataIT {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) { TestDatabase.registerEmpty(registry, "songtu_demo"); }

    @Autowired TestRestTemplate http;
    @Autowired JdbcClient jdbc;

    @Test
    @DisplayName("SRS 8.2 mục 1: dữ liệu mẫu tạo xong thì hàng đợi có người, doanh thu khớp phiếu thu")
    void seedsAConsistentClinic() {
        String token = http.postForObject("/api/v1/auth/login", Map.of("login", "chu@songtu.example", "password", DemoData.PASSWORD), JsonNode.class).path("accessToken").asText();
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        LocalDate today = LocalDate.now();
        JsonNode report = http.exchange("/api/v1/admin/reports/revenue?by=WEEK&from=" + today.minusDays(16) + "&to=" + today.plusDays(2), HttpMethod.GET, new HttpEntity<>(h), JsonNode.class).getBody();
        long paid = jdbc.sql("SELECT SUM(paid - refunded) FROM invoices").query(Long.class).single();
        assertTrue(paid > 10_000_000, "doanh thu mẫu " + paid);
        assertEquals(paid, report.path("sum").path("net").asLong());
        JsonNode queue = http.exchange("/api/v1/desk/queue", HttpMethod.GET, new HttpEntity<>(h), JsonNode.class).getBody();
        assertTrue(queue.toString().contains("WAITING") && queue.toString().contains("IN_ROOM"));
    }
}
