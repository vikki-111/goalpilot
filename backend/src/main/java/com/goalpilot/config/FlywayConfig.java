package com.goalpilot.config;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Flyway migrations run before JPA validates the schema.
 *
 * Spring Boot's Flyway auto-configuration is NOT active with this starter combination:
 * removing this bean and {@link JpaOrderingConfig} leaves Hibernate validating against an
 * empty database ("missing table [achievements]"), verified against PostgreSQL 16. Both
 * classes are therefore required, and the bean reads the spring.flyway.* properties from
 * application.yml rather than ignoring them.
 */
@Configuration
public class FlywayConfig {

    @Bean(initMethod = "migrate")
    Flyway flyway(DataSource dataSource,
                  @org.springframework.beans.factory.annotation.Value("${spring.flyway.locations:classpath:db/migration}") String locations,
                  @org.springframework.beans.factory.annotation.Value("${spring.flyway.baseline-on-migrate:true}") boolean baseline) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations(locations.split(","))
                .baselineOnMigrate(baseline)
                .load();
    }
}
