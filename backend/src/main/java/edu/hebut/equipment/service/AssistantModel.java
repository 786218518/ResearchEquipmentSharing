package edu.hebut.equipment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

@Component
class AssistantModel {
    private final ObjectMapper json;
    private final String base;
    private final String model;
    private final String key;
    private final Duration timeout;
    private final boolean allowMock;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    @Autowired
    AssistantModel(ObjectMapper json) {
        this(json, System.getenv("AI_BASE_URL"), System.getenv("AI_MODEL"), System.getenv("AI_API_KEY"),
                Duration.ofSeconds(4), false);
    }

    AssistantModel(ObjectMapper json, String base, String model, String key, Duration timeout, boolean allowMock) {
        this.json = json;
        this.base = base;
        this.model = model;
        this.key = key;
        this.timeout = timeout;
        this.allowMock = allowMock;
    }

    enum Intent { BOOK, CANCEL, RATE, NEWS, UNKNOWN }
    record Classification(Intent intent, String mode) {}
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
        try {
            URI uri = URI.create(base.replaceFirst("/+$", "") + "/chat/completions");
            boolean mock = allowMock && "http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost());
            if ((!mock && !"https".equals(uri.getScheme())) || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getQuery() != null || uri.getFragment() != null || model.length() > 128) {
                return FALLBACK;
            }
            var messages = List.of(
                    Map.of("role", "system", "content", "根据科研仪器平台的领域词组判断用户想了解的流程。仅输出一个标签："
                            + "BOOK 预约，CANCEL 取消，RATE 评价，NEWS 公告。无关、歧义或信息不足输出 UNKNOWN。"),
                    Map.of("role", "user", "content", "对象：" + String.join("、", domain) + "；线索：" + String.join("、", clues)));
            var request = HttpRequest.newBuilder(uri).timeout(timeout)
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(
                            Map.of("model", model, "messages", messages, "max_tokens", 8, "temperature", 0))))
                    .build();
            var pending = client.sendAsync(request, info -> new LimitedBody());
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
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {
            // Provider errors, headers and response bodies must never be logged or echoed.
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
