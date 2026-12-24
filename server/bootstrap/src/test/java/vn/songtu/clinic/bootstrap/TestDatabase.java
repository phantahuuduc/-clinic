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
            container = new MySQLContainer<>("mysql:8.0").withUsername("root").withCommand("--log-bin-trust-function-creators=1");
            container.start();
        }
        registry.add("spring.datasource.url", container::getJdbcUrl);
        registry.add("spring.datasource.username", container::getUsername);
        registry.add("spring.datasource.password", container::getPassword);
    }

    /** Một cơ sở dữ liệu trống riêng, cho kiểm thử không được chạm dữ liệu của lớp khác. */
    static synchronized void registerEmpty(DynamicPropertyRegistry registry, String name) {
        register(new DynamicPropertyRegistry() {
            @Override
            public void add(String key, java.util.function.Supplier<Object> value) {
                registry.add(key, !key.endsWith(".url") ? value : () -> value.get().toString().replaceFirst("(//[^/]+)/[^?]*", "$1/" + name) + (value.get().toString().contains("?") ? "&" : "?") + "createDatabaseIfNotExist=true");
            }
        });
    }
}
