package edu.hebut.equipment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantModelTest {
    private static final String FAKE = "dummy-test-only";
    private final ObjectMapper json = new ObjectMapper();
    private final AtomicInteger requests = new AtomicInteger();
    private HttpServer server;
    private String base;
    private volatile String payload;
    private volatile String authorization;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext("/", exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                payload = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                authorization = exchange.getRequestHeaders().getFirst("Authorization");
                String path = exchange.getRequestURI().getPath();
                int status = switch (path) {
                    case "/quota/chat/completions" -> 429;
                    case "/error/chat/completions" -> 500;
                    case "/redirect/chat/completions" -> 307;
                    default -> 200;
                };
                String choice = switch (path) {
                    case "/v1/chat/completions", "/slow/chat/completions",
                         "/quota/chat/completions", "/error/chat/completions" -> "B";
                    case "/big/chat/completions" -> "B" + " ".repeat(20000);
                    default -> "<a href='https://invalid/'>" + FAKE + "</a>";
                };
                byte[] data = json.writeValueAsBytes(java.util.Map.of("choices",
                        java.util.List.of(java.util.Map.of("message", java.util.Map.of("content", choice)))));
                exchange.getResponseHeaders().add("Location", base + "/v1/chat/completions");
                exchange.sendResponseHeaders(status, 0);
                if (path.startsWith("/slow/")) {
                    try {
                        Thread.sleep(700);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
                exchange.getResponseBody().write(data);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private AssistantService service(String path, String key, boolean mock) {
        var model = new AssistantModel(json, base + path, "mock", key,
                Duration.ofMillis(path.equals("/slow") ? 200 : 2000), mock);
        return new AssistantService(null, null, model, null);
    }

    @Test
    void noKeyAndUnsafeEndpointStayOffline() {
        assertThat(service("/v1", "", true).ask("如何取消预约", null).mode()).isEqualTo("local");
        assertThat(service("/v1", FAKE, false).ask("如何取消预约", null).mode()).isEqualTo("fallback");
        assertThat(service("/v1", FAKE, true).ask("帮我取消预约", null).mode()).isEqualTo("local");
        assertThat(requests.get()).isZero();
    }

    @Test
    void onlyApprovedFaqCrossesBoundary() {
        var reply = service("/v1/", FAKE, true).ask("私人内容123456 简短介绍如何取消预约", 13L);
        assertThat(reply.mode()).isEqualTo("ai");
        assertThat(reply.answer()).startsWith("只能在个人工作台").doesNotContain(FAKE);
        assertThat(payload).contains("如何取消预约").doesNotContain("私人内容", "123456", FAKE, "instrumentId");
        assertThat(authorization).isEqualTo("Bearer " + FAKE);
        assertThat(requests.get()).isOne();
    }

    @Test
    void failureNeverExposesProviderOutput() {
        var local = service("/v1", null, true).ask("如何取消预约", null);
        for (String path : new String[]{"/quota", "/error", "/redirect", "/unsafe", "/big", "/slow"}) {
            var reply = service(path, FAKE, true).ask("如何取消预约", null);
            assertThat(reply.mode()).as(path).isEqualTo("fallback");
            assertThat(reply.answer()).isEqualTo(local.answer());
            assertThat(reply.links()).isEqualTo(local.links());
            assertThat(reply.toString()).doesNotContain(FAKE, "https://", "<a");
        }
        assertThat(requests.get()).isEqualTo(6);
    }
}
