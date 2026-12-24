package vn.songtu.clinic.persistence;

import com.zaxxer.hikari.HikariDataSource;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import vn.songtu.clinic.application.shared.out.UnitOfWork;

/** MySQL thật, tạo bảng một lần cho cả lượt chạy. Dùng IT_DB_URL nếu có, không thì mở bằng Docker. */
final class TestDb {

    static final Db DB;
    static final UnitOfWork TX;

    static {
        HikariDataSource ds = new HikariDataSource();
        String url = System.getenv("IT_DB_URL");
        if (url != null) {
            ds.setJdbcUrl(url);
            ds.setUsername(System.getenv("IT_DB_USER"));
            ds.setPassword(System.getenv("IT_DB_PASSWORD"));
        } else {
            DockerMysql.configure(ds);
        }
        ds.setMaximumPoolSize(20);
        Flyway flyway = Flyway.configure().dataSource(ds).locations("classpath:db/migration").cleanDisabled(false).load();
        flyway.clean();
        flyway.migrate();
        DB = new Db(JdbcClient.create(ds));
        TX = new JdbcUnitOfWork(new DataSourceTransactionManager(ds));
    }

    private TestDb() { }

    /** TRUNCATE không kích hoạt trigger nên dọn được cả bảng nhật ký chỉ thêm. */
    static void empty() {
        List<String> tables = DB.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() "
            + "AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'").list(String.class);
        TX.run(() -> {
            DB.sql("SET FOREIGN_KEY_CHECKS = 0").update();
            tables.forEach(t -> DB.sql("TRUNCATE TABLE " + t).update());
            DB.sql("SET FOREIGN_KEY_CHECKS = 1").update();
        });
    }
}
