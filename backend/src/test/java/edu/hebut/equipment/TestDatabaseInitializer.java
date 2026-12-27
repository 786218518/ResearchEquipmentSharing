package edu.hebut.equipment;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ByteArrayResource;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 在 H2（MySQL 兼容模式）测试库中直接复用生产 schema.sql 与 seed.sql，
 * 仅将 MySQL 专有的 DATE_ADD/DATE_SUB(..., INTERVAL n DAY) 语法转换为 H2 等价表达式。
 */
@TestConfiguration
public class TestDatabaseInitializer {
    private static final Pattern DATE_SUB_PATTERN =
            Pattern.compile("DATE_SUB\\(([^,]+),\\s*INTERVAL\\s+(\\d+)\\s+DAY\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_ADD_PATTERN =
            Pattern.compile("DATE_ADD\\(([^,]+),\\s*INTERVAL\\s+(\\d+)\\s+DAY\\)", Pattern.CASE_INSENSITIVE);

    @Bean
    public InitializingBean initTestDatabase(DataSource dataSource) {
        return () -> {
            // Hard guard: refuse to run test fixture SQL against any non-in-memory H2 datasource.
            try (var checkCon = dataSource.getConnection()) {
                String jdbcUrl = checkCon.getMetaData().getURL();
                if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:h2:mem:")) {
                    throw new IllegalStateException("TestDatabaseInitializer 仅允许在内存 H2 数据库上运行，拒绝连接: " + jdbcUrl);
                }
            }

            String seed = new ClassPathResource("db/seed.sql").getContentAsString(StandardCharsets.UTF_8);
            seed = DATE_SUB_PATTERN.matcher(seed).replaceAll("DATEADD('DAY', -$2, $1)");
            seed = DATE_ADD_PATTERN.matcher(seed).replaceAll("DATEADD('DAY', $2, $1)");
            seed = seed.replace("CURDATE()", "CURRENT_DATE");
            seed = seed.replace("NOW()", "CURRENT_TIMESTAMP");

            ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
            populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
            populator.addScript(new ClassPathResource("db/schema.sql"));
            populator.addScript(new ByteArrayResource(seed.getBytes(StandardCharsets.UTF_8)));
            populator.execute(dataSource);

            // H2 does not automatically advance AUTO_INCREMENT past explicit seed IDs.
            try (var con = dataSource.getConnection(); var st = con.createStatement()) {
                for (String table : new String[]{"units", "users", "instruments", "bookings", "ratings", "news", "feedback"}) {
                    try (var rs = st.executeQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM " + table)) {
                        if (rs.next()) {
                            long nextId = rs.getLong(1);
                            st.execute("ALTER TABLE " + table + " ALTER COLUMN id RESTART WITH " + nextId);
                        }
                    }
                }
            }
        };
    }
}
