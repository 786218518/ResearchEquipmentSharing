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

    record Answer(String text, String mode) {}

    // Only canonical FAQ prompts and reviewed answers cross the boundary. Never pass raw user input.
    Answer select(String topic, String standard, String concise) {
        if (base == null || base.isBlank() || model == null || model.isBlank() || key == null || key.isBlank()) {
            return new Answer(standard, "local");
        }
        try {
            URI uri = URI.create(base.replaceFirst("/+$", "") + "/chat/completions");
            boolean mock = allowMock && "http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost());
            if ((!mock && !"https".equals(uri.getScheme())) || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getQuery() != null || uri.getFragment() != null || model.length() > 128) {
                return new Answer(standard, "fallback");
            }
            var messages = List.of(
                    Map.of("role", "system", "content", "为用户选择最合适的完整答复。仅输出 A 或 B。"),
                    Map.of("role", "user", "content", topic + "\nA. " + standard + "\nB. " + concise));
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
                    if ("A".equals(choice)) return new Answer(standard, "ai");
                    if ("B".equals(choice)) return new Answer(concise, "ai");
                }
            } finally {
                pending.cancel(true);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {
            // Provider errors, headers and response bodies must never be logged or echoed.
        }
        return new Answer(standard, "fallback");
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
