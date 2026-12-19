package br.com.psicopdg;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

public final class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String PROPERTY_SOURCE_NAME = "postgresDatabaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (databaseUrl == null || databaseUrl.isBlank()) return;

        URI uri;
        try {
            uri = URI.create(databaseUrl.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("DATABASE_URL não contém uma URL PostgreSQL válida.");
        }

        String scheme = uri.getScheme();
        if (!"postgres".equalsIgnoreCase(scheme) && !"postgresql".equalsIgnoreCase(scheme)) return;
        if (uri.getHost() == null || uri.getRawPath() == null || uri.getRawPath().length() < 2) {
            throw new IllegalArgumentException("DATABASE_URL deve informar o host e o banco PostgreSQL.");
        }

        String authority = uri.getRawAuthority();
        String userInfo = uri.getRawUserInfo();
        int userInfoEnd = authority.lastIndexOf('@');
        String hostAuthority = userInfoEnd >= 0 ? authority.substring(userInfoEnd + 1) : authority;

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://")
            .append(hostAuthority)
            .append(uri.getRawPath());
        if (uri.getRawQuery() != null) jdbcUrl.append('?').append(uri.getRawQuery());

        var properties = new LinkedHashMap<String, Object>();
        properties.put("spring.datasource.url", jdbcUrl.toString());

        if (userInfo != null) {
            int separator = userInfo.indexOf(':');
            String username = separator < 0 ? userInfo : userInfo.substring(0, separator);
            properties.put("spring.datasource.username", decodeUserInfo(username));
            if (separator >= 0) {
                properties.put("spring.datasource.password", decodeUserInfo(userInfo.substring(separator + 1)));
            }
        }

        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, properties));
    }

    private String decodeUserInfo(String value) {
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
