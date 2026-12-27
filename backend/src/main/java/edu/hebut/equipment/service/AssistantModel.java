package edu.hebut.equipment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hebut.equipment.config.AppConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

@Component
class AssistantModel {
    private final ObjectMapper json;
    private final String base;
    private final String model;
    private final String key;
    private final Duration timeout;
    private final boolean allowMock;
    private final Clock clock;
    private final ReentrantLock slot = new ReentrantLock();
    private final ArrayDeque<Instant> recent = new ArrayDeque<>();
    private final LinkedHashMap<String, Cached> cache = new LinkedHashMap<>();
    private LocalDate budgetDay;
    private int attempts;
    private volatile Instant cooldownUntil = Instant.MIN;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    @Autowired
    AssistantModel(ObjectMapper json, Clock clock) {
        this(json, System.getenv("AI_BASE_URL"), System.getenv("AI_MODEL"), System.getenv("AI_API_KEY"),
                Duration.ofSeconds(4), false, clock);
    }

    AssistantModel(ObjectMapper json, String base, String model, String key, Duration timeout, boolean allowMock, Clock clock) {
        this.json = json;
        this.base = base;
        this.model = model;
        this.key = key;
        this.timeout = timeout;
        this.allowMock = allowMock;
        this.clock = clock;
    }

    enum Intent { BOOK, CANCEL, RATE, NEWS, UNKNOWN }
    // Never expose arbitrary deployment configuration or a provider-supplied model name.
    String publicModel() {
        return "gpt-6.1-sol".equals(model) && !model.equals(key) ? "gpt-6.1-sol" : null;
    }

    private URI endpoint() {
        if (base == null || base.isBlank() || model == null || model.isBlank() || model.length() > 128
                || key == null || key.isBlank() || !key.matches("[!-~]+")) return null;
        try {
            URI uri = URI.create(base.replaceFirst("/+$", "") + "/chat/completions");
            boolean mock = allowMock && "http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost());
            if ((!mock && !"https".equals(uri.getScheme())) || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getQuery() != null || uri.getFragment() != null || uri.getPort() > 65535) return null;
            return uri;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    boolean available() {
        if (endpoint() == null || !slot.tryLock()) return false;
        try {
            return hasBudget(clock.instant());
        } finally {
            slot.unlock();
        }
    }

    record Classification(Intent intent, String mode) {}
    private record Cached(Classification result, Instant expires) {}
    private static final Classification FALLBACK = new Classification(Intent.UNKNOWN, "fallback");
    private static final List<String> DOMAIN = List.of("机器", "仪器", "设备", "申请", "时段", "机时", "平台", "实验室", "大厅");
    private static final List<String> CLUES = List.of("用完", "结束", "打分", "写评语", "留星", "计划变了", "没批",
            "撤回", "不去了", "退掉", "想用", "占个", "排期", "排队", "怎么申请", "新消息", "新动态", "最新消息", "新发布");

    // Return only literals from the whitelist, never substrings supplied by the caller.
    private static List<String> phrases(List<String> vocabulary, String question) {
        return vocabulary.stream().filter(question::contains)
                .sorted(java.util.Comparator.comparingInt(question::indexOf)).toList();
    }

    Classification classify(String question) {
        var domain = phrases(DOMAIN, question);
        var clues = phrases(CLUES, question);
        if (domain.isEmpty() || clues.isEmpty()) return null;
        if (domain.equals(List.of("申请")) && !(clues.contains("没批") && clues.contains("撤回"))) return null;
        if (base == null || base.isBlank() || model == null || model.isBlank() || key == null || key.isBlank()) {
            return new Classification(Intent.UNKNOWN, "local");
        }
        // One model request at a time, without queuing servlet threads or locking local queries.
        if (!slot.tryLock()) return FALLBACK;
        try {
            String terms = "对象：" + String.join("、", domain) + "；线索：" + String.join("、", clues);
            Instant now = clock.instant();
            cache.values().removeIf(entry -> !now.isBefore(entry.expires()));
            Cached hit = cache.get(terms);
            if (hit != null) return hit.result();
            URI uri = endpoint();
            if (uri == null || !hasBudget(now)) return FALLBACK;
            recent.addLast(now);
            attempts++;
            Classification result = request(uri, terms);
            if (result.intent() != Intent.UNKNOWN) {
                if (cache.size() >= 32) cache.remove(cache.keySet().iterator().next());
                cache.put(terms, new Cached(result, clock.instant().plusSeconds(300)));
            }
            return result;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {
            // Provider errors, headers and response bodies must never be logged or echoed.
        } finally {
            slot.unlock();
        }
        return FALLBACK;
    }

    // Failed attempts count too. The rolling minute is independent of the Beijing day boundary.
    private boolean hasBudget(Instant now) {
        LocalDate today = now.atZone(AppConfig.BEIJING_ZONE).toLocalDate();
        if (budgetDay == null || today.isAfter(budgetDay)) {
            budgetDay = today;
            attempts = 0;
        }
        while (!recent.isEmpty() && !recent.peekFirst().isAfter(now.minusSeconds(60))) recent.removeFirst();
        return !now.isBefore(cooldownUntil) && recent.size() < 5 && attempts < 30;
    }

    private Classification request(URI uri, String terms) throws Exception {
        var messages = List.of(
                Map.of("role", "system", "content", "仪器流程分类：预约排期 BOOK，取消撤回 CANCEL，使用后打分 RATE，公告 NEWS，其他 UNKNOWN。"
                        + "只输出一个大写英文标签，禁止解释、标点、引号或 Markdown。"),
                Map.of("role", "user", "content", terms));
        var request = HttpRequest.newBuilder(uri).timeout(timeout)
                .header("Authorization", "Bearer " + key)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(
                        Map.of("model", model, "messages", messages, "max_tokens", 8, "temperature", 0))))
                .build();
        var pending = client.sendAsync(request, info -> {
            if (info.statusCode() == 429) cooldownUntil = clock.instant().plusSeconds(60);
            return new LimitedBody();
        });
        try {
            var response = pending.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() == 200) {
                String choice = json.readTree(response.body()).at("/choices/0/message/content").asText("").strip();
                Intent intent = Intent.valueOf(choice);
                return intent == Intent.UNKNOWN ? FALLBACK : new Classification(intent, "ai");
            }
        } finally {
            pending.cancel(true);
        }
        return FALLBACK;
    }

    // Cap streamed responses even without Content-Length.
    private static final class LimitedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final HttpResponse.BodySubscriber<byte[]> delegate = HttpResponse.BodySubscribers.ofByteArray();
        private Flow.Subscription subscription;
        private long remaining = 16384;

        public CompletionStage<byte[]> getBody() { return delegate.getBody(); }
        public void onSubscribe(Flow.Subscription subscription) {
            this.subscription = subscription;
            delegate.onSubscribe(subscription);
        }
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer buffer : buffers) {
                remaining -= buffer.remaining();
                if (remaining < 0) {
                    subscription.cancel();
                    delegate.onError(new IOException("Response too large"));
                    return;
                }
            }
            delegate.onNext(buffers);
        }
        public void onError(Throwable error) { delegate.onError(error); }
        public void onComplete() { delegate.onComplete(); }
    }
}
