package com.inventory.saas.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseEnvironmentPostProcessorTest {

    @Test
    void convertsRailwayPostgresDatabaseUrlToJdbc() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("DATABASE_URL", "postgresql://postgres:secretPass123@postgres.railway.internal:5432/railway");

        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://postgres.railway.internal:5432/railway");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("postgres");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("secretPass123");
    }

    @Test
    void convertsRailwayPgHostVarsWhenDatabaseUrlAbsent() {
        MockEnvironment env = new MockEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("pg", Map.of(
                "PGHOST", "roundhouse.proxy.rlwy.net",
                "PGPORT", "15432",
                "PGDATABASE", "railway",
                "PGUSER", "postgres",
                "PGPASSWORD", "pgpass"
        )));

        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://roundhouse.proxy.rlwy.net:15432/railway");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("postgres");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("pgpass");
    }

    @Test
    void respectsExplicitSpringDatasourceUrlAndSkipsInTestProfile() {
        MockEnvironment explicitEnv = new MockEnvironment();
        explicitEnv.setProperty("SPRING_DATASOURCE_URL", "jdbc:postgresql://custom:5432/mydb");
        explicitEnv.setProperty("DATABASE_URL", "postgresql://other:pass@ignored:5432/db");

        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(explicitEnv, new SpringApplication());
        assertThat(explicitEnv.getProperty("spring.datasource.url")).isNull();

        MockEnvironment testEnv = new MockEnvironment();
        testEnv.setActiveProfiles("test");
        testEnv.setProperty("DATABASE_URL", "postgresql://other:pass@ignored:5432/db");
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(testEnv, new SpringApplication());
        assertThat(testEnv.getProperty("spring.datasource.url")).isNull();
    }
}
