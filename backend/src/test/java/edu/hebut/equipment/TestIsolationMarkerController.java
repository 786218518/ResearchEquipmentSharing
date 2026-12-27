package edu.hebut.equipment;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.Map;
import java.util.UUID;

/**
 * 仅位于 test classpath 的只读隔离标识端点（不会打入正式 jar）。
 * 仅在确认当前 DataSource 为内存 H2 (jdbc:h2:mem:) 时返回本进程随机 instanceId，
 * 供自动化联调脚本确认直连后端与前端代理指向同一隔离测试实例。
 */
@RestController
@Profile("test")
public class TestIsolationMarkerController {
    private static final String INSTANCE_ID = UUID.randomUUID().toString();
    private final DataSource dataSource;

    public TestIsolationMarkerController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/api/_test/isolation")
    public ResponseEntity<?> isolationMarker() {
        try (Connection conn = dataSource.getConnection()) {
            String url = conn.getMetaData().getURL();
            if (url != null && url.startsWith("jdbc:h2:mem:")) {
                return ResponseEntity.ok(Map.of(
                        "isolated", true,
                        "database", "h2-mem",
                        "instanceId", INSTANCE_ID
                ));
            }
        } catch (Exception ignored) {
            // Do not expose connection details or driver exceptions.
        }
        return ResponseEntity.status(403).body(Map.of("message", "非内存 H2 隔离测试实例"));
    }
}
