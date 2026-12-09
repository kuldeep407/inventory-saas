package com.inventory.saas.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Automatically converts Railway / PaaS DATABASE_URL (postgres:// or postgresql://)
 * or individual PGHOST/PGPORT/PGDATABASE/PGUSER/PGPASSWORD variables into Spring Boot
 * JDBC datasource properties when SPRING_DATASOURCE_URL is not explicitly supplied.
 */
public class DatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String PROPERTY_SOURCE_NAME = "railwayDatabasePropertySource";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (Arrays.asList(environment.getActiveProfiles()).contains("test")) {
            return;
        }

        String explicitJdbcUrl = environment.getProperty("SPRING_DATASOURCE_URL");
        if (StringUtils.hasText(explicitJdbcUrl)) {
            return;
        }

        Map<String, Object> props = new HashMap<>();
        String databaseUrl = environment.getProperty("DATABASE_URL");

        if (StringUtils.hasText(databaseUrl)) {
            String trimmed = databaseUrl.trim();
            if (trimmed.startsWith("jdbc:")) {
                props.put("spring.datasource.url", trimmed);
            } else if (trimmed.startsWith("postgres://") || trimmed.startsWith("postgresql://")) {
                parsePostgresUri(trimmed, props);
            }
        } else if (StringUtils.hasText(environment.getProperty("PGHOST"))) {
            String host = environment.getProperty("PGHOST").trim();
            String port = environment.getProperty("PGPORT", "5432").trim();
            String dbName = environment.getProperty("PGDATABASE", "railway").trim();
            props.put("spring.datasource.url", "jdbc:postgresql://" + host + ":" + port + "/" + dbName);

            String pgUser = environment.getProperty("PGUSER");
            String pgPassword = environment.getProperty("PGPASSWORD");
            if (StringUtils.hasText(pgUser)) {
                props.put("spring.datasource.username", pgUser);
            }
            if (pgPassword != null) {
                props.put("spring.datasource.password", pgPassword);
            }
        }

        if (!props.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, props));
        }
    }

    private void parsePostgresUri(String rawUri, Map<String, Object> props) {
        try {
            URI uri = URI.create(rawUri);
            String host = uri.getHost();
            if (!StringUtils.hasText(host)) {
                return;
            }
            int port = uri.getPort() > 0 ? uri.getPort() : 5432;
            String path = uri.getPath() != null ? uri.getPath().replaceFirst("^/", "") : "railway";
            String query = StringUtils.hasText(uri.getQuery()) ? "?" + uri.getQuery() : "";

            props.put("spring.datasource.url", "jdbc:postgresql://" + host + ":" + port + "/" + path + query);

            String userInfo = uri.getRawUserInfo();
            if (StringUtils.hasText(userInfo)) {
                String[] parts = userInfo.split(":", 2);
                props.put("spring.datasource.username", URLDecoder.decode(parts[0], StandardCharsets.UTF_8));
                if (parts.length > 1) {
                    props.put("spring.datasource.password", URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Fall back to default application.yml datasource properties
        }
    }
}
