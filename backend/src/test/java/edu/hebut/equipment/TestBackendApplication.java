package edu.hebut.equipment;

import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.Import;

import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

/**
 * 仅位于 test classpath 的隔离联调启动类（不会进入正式 jar）。
 * 强制使用 test profile、内存 H2 数据源，并仅绑定 127.0.0.1（默认端口 18080）。
 */
@Import(TestDatabaseInitializer.class)
public class TestBackendApplication {
    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));

        // Refuse to start if caller attempts to override DB_URL or spring.datasource.url to a non-in-memory DB.
        String envUrl = System.getenv("SPRING_DATASOURCE_URL");
        String propUrl = System.getProperty("spring.datasource.url");
        if (envUrl != null && !envUrl.isBlank() && !envUrl.startsWith("jdbc:h2:mem:")) {
            throw new IllegalStateException("禁止将测试启动类连接到非内存 H2 数据源: " + envUrl);
        }
        if (propUrl != null && !propUrl.isBlank() && !propUrl.startsWith("jdbc:h2:mem:")) {
            throw new IllegalStateException("禁止将测试启动类连接到非内存 H2 数据源: " + propUrl);
        }

        String port = System.getProperty("server.port",
                System.getenv().getOrDefault("TEST_SERVER_PORT", "18080"));

        SpringApplication app = new SpringApplication(
                ResearchEquipmentApplication.class,
                TestDatabaseInitializer.class,
                TestIsolationMarkerController.class
        );
        app.setAdditionalProfiles("test");
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("server.address", "127.0.0.1");
        defaults.put("server.port", port);
        defaults.put("spring.datasource.url", "jdbc:h2:mem:equipment_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        defaults.put("spring.datasource.driver-class-name", "org.h2.Driver");
        defaults.put("spring.datasource.username", "sa");
        defaults.put("spring.datasource.password", "");
        defaults.put("spring.sql.init.mode", "never");
        app.setDefaultProperties(defaults);
        app.run(args);
    }
}
