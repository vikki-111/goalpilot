package com.goalpilot.config;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Flyway migrations run before JPA validates the schema.
 *
 * Spring Boot's Flyway auto-configuration is not active in this starter set, so the
 * migration is an explicit bean; {@code spring.jpa.defer-datasource-initialization}
 * is irrelevant here because validation (ddl-auto=validate) needs the tables to exist.
 * The EntityManagerFactory is ordered after this bean in {@link JpaOrderingConfig}.
 */
@Configuration
public class FlywayConfig {

    @Bean(initMethod = "migrate")
    Flyway flyway(DataSource dataSource) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();
    }
}
