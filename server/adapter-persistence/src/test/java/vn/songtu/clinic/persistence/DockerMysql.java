package vn.songtu.clinic.persistence;

import com.zaxxer.hikari.HikariDataSource;
import org.testcontainers.containers.MySQLContainer;

/** Tách riêng để chỉ nạp Testcontainers khi thật sự cần. */
final class DockerMysql {

    private DockerMysql() { }

    static void configure(HikariDataSource ds) {
        MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0").withCommand("--log-bin-trust-function-creators=1", "--max-connections=300");
        mysql.start();
        ds.setJdbcUrl(mysql.getJdbcUrl());
        ds.setUsername(mysql.getUsername());
        ds.setPassword(mysql.getPassword());
    }
}
