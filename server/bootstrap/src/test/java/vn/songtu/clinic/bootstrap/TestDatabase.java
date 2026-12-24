package vn.songtu.clinic.bootstrap;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.MySQLContainer;

/** MySQL thật cho kiểm thử: dùng máy chủ có sẵn nếu có IT_DB_URL, không thì tự mở bằng Docker. */
final class TestDatabase {

    private static final String URL = System.getenv("IT_DB_URL");
    private static MySQLContainer<?> container;

    private TestDatabase() { }

    static synchronized void register(DynamicPropertyRegistry registry) {
        if (URL != null) {
            registry.add("spring.datasource.url", () -> URL);
            registry.add("spring.datasource.username", () -> System.getenv("IT_DB_USER"));
            registry.add("spring.datasource.password", () -> System.getenv("IT_DB_PASSWORD"));
            return;
        }
        if (container == null) {
            container = new MySQLContainer<>("mysql:8.0").withCommand("--log-bin-trust-function-creators=1");
            container.start();
        }
        registry.add("spring.datasource.url", container::getJdbcUrl);
        registry.add("spring.datasource.username", container::getUsername);
        registry.add("spring.datasource.password", container::getPassword);
    }
}
