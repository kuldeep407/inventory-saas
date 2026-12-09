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
import java.util.List;
import java.util.Map;

/**
 * Automatically converts Railway / PaaS PostgreSQL variables (DATABASE_URL, DATABASE_PRIVATE_URL,
 * POSTGRES_URL, or PGHOST/PGPORT/PGDATABASE/PGUSER/PGPASSWORD) into Spring Boot JDBC properties
 * when SPRING_DATASOURCE_URL is not explicitly set.
 */
public class DatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {

    private static final String PROPERTY_SOURCE_NAME = "railwayDatabasePropertySource";
    private static final List<String> URL_KEYS = List.of(
            "DATABASE_URL",
            "DATABASE_PRIVATE_URL",
            "POSTGRES_URL",
            "POSTGRESQL_URL"
    );

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        if (Arrays.asList(environment.getActiveProfiles()).contains("test")) {
            return;
        }

        String explicitJdbcUrl = getProp(environment, "SPRING_DATASOURCE_URL");
        if (StringUtils.hasText(explicitJdbcUrl)) {
            return;
        }

        Map<String, Object> props = new HashMap<>();

        String rawDbUrl = null;
        String matchedKey = null;
        for (String key : URL_KEYS) {
            String val = getProp(environment, key);
            if (StringUtils.hasText(val)) {
                rawDbUrl = val.trim();
                matchedKey = key;
                break;
            }
        }

        if (StringUtils.hasText(rawDbUrl)) {
            if (rawDbUrl.startsWith("jdbc:")) {
                props.put("spring.datasource.url", rawDbUrl);
            } else if (rawDbUrl.startsWith("postgres://") || rawDbUrl.startsWith("postgresql://")) {
                parsePostgresUri(rawDbUrl, props);
            }
        } else if (StringUtils.hasText(getProp(environment, "PGHOST"))) {
            matchedKey = "PGHOST";
            String host = getProp(environment, "PGHOST").trim();
            String port = StringUtils.hasText(getProp(environment, "PGPORT"))
                    ? getProp(environment, "PGPORT").trim()
                    : "5432";
            String dbName = StringUtils.hasText(getProp(environment, "PGDATABASE"))
                    ? getProp(environment, "PGDATABASE").trim()
                    : "railway";

            props.put("spring.datasource.url", "jdbc:postgresql://" + host + ":" + port + "/" + dbName);

            String pgUser = firstNonBlank(getProp(environment, "PGUSER"), getProp(environment, "POSTGRES_USER"));
            String pgPassword = firstNonNull(getProp(environment, "PGPASSWORD"), getProp(environment, "POSTGRES_PASSWORD"));
            if (StringUtils.hasText(pgUser)) {
                props.put("spring.datasource.username", pgUser);
            }
            if (pgPassword != null) {
                props.put("spring.datasource.password", pgPassword);
            }
        }

        if (!props.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, props));
            System.out.println("[DatabaseEnvironmentPostProcessor] Configured PostgreSQL datasource from " + matchedKey
                    + " -> " + props.get("spring.datasource.url"));
        } else {
            System.out.println("[DatabaseEnvironmentPostProcessor] WARNING: Neither SPRING_DATASOURCE_URL, DATABASE_URL, nor PGHOST is set. Falling back to default localhost:5432.");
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
            if (!StringUtils.hasText(path)) {
                path = "railway";
            }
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
            // Fall back safely if URI cannot be parsed
        }
    }

    private String getProp(ConfigurableEnvironment env, String key) {
        String val = env.getProperty(key);
        if (!StringUtils.hasText(val)) {
            val = System.getenv(key);
        }
        return val;
    }

    private String firstNonBlank(String a, String b) {
        return StringUtils.hasText(a) ? a.trim() : (StringUtils.hasText(b) ? b.trim() : null);
    }

    private String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }
}
