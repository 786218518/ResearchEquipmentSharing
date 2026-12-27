package edu.hebut.equipment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AssistantModelTest {
    private static final String FAKE = "dummy-test-only";
    private static final String RATE = "机器用完了去哪儿打分？";
    private static final String CANCEL = "计划变了，还没批，能撤回申请吗？";
    private final ObjectMapper json = new ObjectMapper();
    private final AtomicInteger requests = new AtomicInteger();
    private final Clock clock = mock(Clock.class);
    private final ContentService content = mock(ContentService.class);
    private final CountDownLatch entered = new CountDownLatch(1);
    private final CountDownLatch release = new CountDownLatch(1);
    private Instant now = Instant.parse("2026-12-27T15:50:00Z");
    private HttpServer server;
    private String base;
    private volatile String payload;
    private volatile String authorization;

    @BeforeEach
    void start() throws Exception {
        when(clock.instant()).thenAnswer(call -> now);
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
                String terms = json.readTree(payload).at("/messages/1/content").asText();
                String choice = switch (path) {
                    case "/v1/chat/completions" -> switch (terms) {
                        case "对象：机器；线索：用完、打分" -> "RATE";
                        case "对象：申请；线索：计划变了、没批、撤回" -> "CANCEL";
                        case "对象：设备；线索：想用、排期" -> "BOOK";
                        case "对象：平台；线索：新动态" -> "NEWS";
                        default -> "UNKNOWN";
                    };
                    case "/hold/chat/completions", "/slow/chat/completions", "/quota/chat/completions", "/error/chat/completions" -> "RATE";
                    case "/big/chat/completions" -> "RATE" + " ".repeat(20000);
                    case "/extra/chat/completions" -> "RATE 评价";
                    default -> "<a href='https://invalid/'>" + FAKE + "</a>";
                };
                byte[] data = json.writeValueAsBytes(java.util.Map.of("choices",
                        java.util.List.of(java.util.Map.of("message", java.util.Map.of("content", choice)))));
                exchange.getResponseHeaders().add("Location", base + "/v1/chat/completions");
                exchange.sendResponseHeaders(status, 0);
                if (path.startsWith("/hold/")) {
                    entered.countDown();
                    try {
                        release.await(4, TimeUnit.SECONDS);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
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
                Duration.ofMillis(path.equals("/slow") ? 200 : 2000), mock, clock);
        return new AssistantService(mock(InstrumentService.class), content, model, Clock.systemUTC());
    }

    @Test
    void statusUsesNoQuotaAndOnlyAiRepliesIdentifyThePermittedModel() {
        assertThat(service("/v1", "", true).status().enabled()).isFalse();
        assertThat(service("/v1", FAKE, false).status().enabled()).isFalse();
        assertThat(service("/v1", FAKE, true).status().model()).isNull();
        var gateway = new AssistantModel(json, base + "/v1", "gpt-6.1-sol", FAKE, Duration.ofSeconds(2), true, clock);
        var assistant = new AssistantService(mock(InstrumentService.class), content, gateway, clock);
        for (int i = 0; i < 8; i++) {
            assertThat(assistant.status()).isEqualTo(new AssistantService.Status(true, "gpt-6.1-sol"));
        }
        assertThat(requests.get()).isZero();
        assertThat(assistant.ask("如何取消预约？", null).aiModel()).isNull();
        assertThat(assistant.ask(RATE, null).aiModel()).isEqualTo("gpt-6.1-sol");
        assertThat(assistant.ask(RATE, null).aiModel()).isEqualTo("gpt-6.1-sol");
        assertThat(requests.get()).isOne();
        assertThat(assistant.ask("机器用完", null).aiModel()).isNull();
    }

    @Test
    void noKeyAndUnsafeEndpointStayOffline() {
        assertThat(service("/v1", "", true).ask(RATE, null).mode()).isEqualTo("local");
        assertThat(service("/v1", FAKE, false).ask(CANCEL, null).mode()).isEqualTo("fallback");
        var configured = service("/v1", FAKE, true);
        for (String question : new String[]{"怎么取消我的预约？", "如何预约", "如何评价", "最新公告", "天气如何", "怎么申请奖学金",
                "帮我撤回申请", "机器用完了帮我打分", "我的令牌" + RATE, "这台仪器明天能预约吗？",
                "帮我查一下明天能预约的显微镜", "明天上午哪些仪器可以预约？", "北辰校区有哪些仪器？"}) {
            assertThat(configured.ask(question, null).mode()).as(question).isEqualTo("local");
        }
        assertThat(requests.get()).isZero();
    }

    @Test
    void onlyWhitelistedTermsCrossBoundary() {
        var configured = service("/v1/", FAKE, true);
        var reply = configured.ask("张某 13800000000 private@example.org Bearer abc123 " + RATE, 13L);
        assertThat(reply.mode()).isEqualTo("ai");
        assertThat(reply.answer()).isEqualTo(configured.ask("怎么评价", null).answer()).contains("已完成");
        assertThat(payload).contains("对象：机器；线索：用完、打分")
                .doesNotContain("张某", "13800000000", "private", "Bearer", "abc123", RATE, FAKE, "instrumentId");
        assertThat(authorization).isEqualTo("Bearer " + FAKE);
        var cancel = configured.ask(CANCEL, null);
        assertThat(cancel.mode()).isEqualTo("ai");
        assertThat(cancel.answer()).isEqualTo(configured.ask("怎么取消我的预约", null).answer()).contains("待审核");
        assertThat(configured.ask("想用设备怎么排期", null).answer()).contains("30 天");
        assertThat(configured.ask("平台有什么新动态", null).links().get(0).path()).isEqualTo("/news");
        assertThat(configured.ask("机器用完", null).mode()).isEqualTo("fallback");
        assertThat(requests.get()).isEqualTo(5);
    }

    @Test
    void onlySuccessfulIntentIsCachedAndNewsIsAlwaysFresh() {
        var configured = service("/v1", FAKE, true);
        assertThat(configured.ask("甲" + RATE, 1L).mode()).isEqualTo("ai");
        assertThat(configured.ask("乙" + RATE, 11L).mode()).isEqualTo("ai");
        assertThat(requests.get()).isOne();
        configured.ask("平台有什么新动态", null);
        configured.ask("请问平台有什么新动态", null);
        verify(content, times(2)).listNews();
        assertThat(requests.get()).isEqualTo(2);
        now = now.plusSeconds(300);
        assertThat(configured.ask(RATE, null).mode()).isEqualTo("ai");
        assertThat(requests.get()).isEqualTo(3);
    }

    @Test
    void limitsCountFailuresAndResetAtBeijingMidnight() {
        var configured = service("/v1", FAKE, true);
        for (int minute = 0; minute < 6; minute++) {
            for (int i = 0; i < 5; i++) configured.ask("机器用完", null); // UNKNOWN
            now = now.plusSeconds(59);
            assertThat(configured.ask(RATE, null).mode()).isEqualTo("fallback");
            assertThat(requests.get()).isEqualTo(5 * (minute + 1));
            now = now.plusSeconds(1);
        }
        now = Instant.parse("2026-12-27T15:59:59Z");
        assertThat(configured.ask(RATE, null).mode()).isEqualTo("fallback");
        assertThat(configured.ask("如何预约", null).mode()).isEqualTo("local");
        assertThat(requests.get()).isEqualTo(30);
        now = now.plusSeconds(1);
        assertThat(configured.ask(RATE, null).mode()).isEqualTo("ai");
        assertThat(requests.get()).isEqualTo(31);
    }

    @Test
    void quotaResponseCoolsDownAllIntents() {
        var configured = service("/quota", FAKE, true);
        assertThat(configured.ask(RATE, null).mode()).isEqualTo("fallback");
        assertThat(configured.status().enabled()).isFalse();
        now = now.plusSeconds(59);
        configured.ask(CANCEL, null);
        assertThat(requests.get()).isOne();
        now = now.plusSeconds(1);
        assertThat(configured.status().enabled()).isTrue();
        configured.ask(CANCEL, null);
        assertThat(requests.get()).isEqualTo(2);
    }

    @Test
    void busyModelDoesNotQueueDuplicatesOrLocalQuestions() throws Exception {
        var configured = service("/hold", FAKE, true);
        var first = CompletableFuture.supplyAsync(() -> configured.ask(RATE, null));
        try {
            assertThat(entered.await(2, TimeUnit.SECONDS)).isTrue();
            assertThat(configured.status().enabled()).isFalse();
            assertThat(configured.ask(RATE, null).mode()).isEqualTo("fallback");
            assertThat(configured.ask(CANCEL, null).mode()).isEqualTo("fallback");
            assertThat(configured.ask("如何取消预约", null).mode()).isEqualTo("local");
        } finally {
            release.countDown();
        }
        assertThat(first.get(2, TimeUnit.SECONDS).mode()).isEqualTo("ai");
        assertThat(requests.get()).isOne();
    }

    @Test
    void failureNeverExposesProviderOutput() {
        var local = service("/v1", null, true).ask(RATE, null);
        for (String path : new String[]{"/quota", "/error", "/redirect", "/unsafe", "/big", "/slow", "/extra"}) {
            var reply = service(path, FAKE, true).ask(RATE, null);
            assertThat(reply.mode()).as(path).isEqualTo("fallback");
            assertThat(reply.answer()).isEqualTo(local.answer());
            assertThat(reply.links()).isEqualTo(local.links());
            assertThat(reply.toString()).doesNotContain(FAKE, "https://", "<a");
        }
        assertThat(requests.get()).isEqualTo(7);
    }
}
