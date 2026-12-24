package vn.songtu.clinic.bootstrap;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.persistence.Db;
import vn.songtu.clinic.persistence.JdbcUnitOfWork;

@Configuration
class PersistenceConfig {

    @Bean
    Db db(JdbcClient jdbc) { return new Db(jdbc); }

    @Bean
    UnitOfWork unitOfWork(PlatformTransactionManager manager) { return new JdbcUnitOfWork(manager); }
}
