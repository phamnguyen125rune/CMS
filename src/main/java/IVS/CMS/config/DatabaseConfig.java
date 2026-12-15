package IVS.CMS.config;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.zaxxer.hikari.HikariDataSource;

@Configuration
public class DatabaseConfig {

    private static final String DEFAULT_MYSQL_PARAMS =
            "useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";

    @Bean
    public DataSource dataSource(
            @Value("${spring.datasource.url}") String dbUrl,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password,
            @Value("${spring.datasource.driver-class-name}") String driverClassName) throws Exception {

        Class.forName(driverClassName);

        if (dbUrl != null && dbUrl.startsWith("jdbc:mysql://")) {
            createDatabase(dbUrl, username, password);
        }

        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setDriverClassName(driverClassName);
        dataSource.setJdbcUrl(dbUrl);
        dataSource.setUsername(username);
        dataSource.setPassword(password);

        return dataSource;
    }

    private void createDatabase(String dbUrl, String username, String password) throws Exception {
        URI uri = URI.create(dbUrl.substring("jdbc:".length()));
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return;
        }

        String portPart = uri.getPort() > 0 ? ":" + uri.getPort() : "";
        String rawPath = uri.getPath() != null ? uri.getPath().replaceFirst("^/+", "") : "";
        String dbName = rawPath.isEmpty() ? "CMS" : rawPath;
        if (!dbName.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("Invalid database name: " + dbName);
        }

        String query = (uri.getRawQuery() != null && !uri.getRawQuery().isBlank())
                ? uri.getRawQuery()
                : DEFAULT_MYSQL_PARAMS;
        String adminUrl = "jdbc:mysql://" + host + portPart + "/?" + query;

        try (Connection connection = DriverManager.getConnection(adminUrl, username, password);
                Statement statement = connection.createStatement()) {
            statement.execute(
                    "CREATE DATABASE IF NOT EXISTS `" + dbName
                            + "` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
    }
}
