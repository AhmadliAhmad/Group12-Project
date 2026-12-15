package com.retail.app.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests the OpenAI client against a local HTTP server that plays the Chat Completions API. */
class OpenAiReorderClientTest {

    private static final List<ReorderInput> INPUTS = List.of(new ReorderInput(1L, "Unitaz", 3, 0, 5, 2, 9));
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private HttpServer server;
    private final AtomicReference<String> lastRequest = new AtomicReference<>();
    private final AtomicReference<String> lastAuth = new AtomicReference<>();
    private volatile int status;
    private volatile String responseBody;
    private volatile long delayMs;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            lastRequest.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            lastAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private OpenAiReorderClient client(Duration timeout) {
        return new OpenAiReorderClient("test-key", "http://127.0.0.1:" + server.getAddress().getPort() + "/v1",
                "gpt-test", "low", timeout);
    }

    private void reply(int status, String body) {
        this.status = status;
        this.responseBody = body;
    }

    private static String completion(String content, String finishReason, String refusal) throws IOException {
        var message = MAPPER.createObjectNode().put("role", "assistant");
        if (content == null) {
            message.putNull("content");
        } else {
            message.put("content", content);
        }
        if (refusal == null) {
            message.putNull("refusal");
        } else {
            message.put("refusal", refusal);
        }
        var body = MAPPER.createObjectNode().put("id", "chatcmpl-test").put("model", "gpt-test");
        body.putArray("choices").addObject().put("index", 0).put("finish_reason", finishReason).set("message", message);
        return MAPPER.writeValueAsString(body);
    }

    @Test
    void parsesAStructuredAnswerAndSendsTheExpectedRequest() throws IOException {
        reply(200, completion("{\"items\":[{\"productId\":1,\"quantity\":7,\"priority\":\"HIGH\",\"reason\":\"Minimumdan aşağı.\"}]}",
                "stop", null));

        ReorderPlan plan = client(Duration.ofSeconds(5)).suggest(INPUTS);

        assertThat(plan.items()).containsExactly(new ReorderItem(1L, 7, ReorderPriority.HIGH, "Minimumdan aşağı."));
        assertThat(lastAuth.get()).isEqualTo("Bearer test-key");

        JsonNode request = MAPPER.readTree(lastRequest.get());
        assertThat(request.path("model").asText()).isEqualTo("gpt-test");
        assertThat(request.path("reasoning_effort").asText()).isEqualTo("low");
        assertThat(request.path("messages").get(0).path("content").asText()).isEqualTo(ReorderPrompt.SYSTEM);
        assertThat(request.path("messages").get(1).path("content").asText()).contains("\"productId\":1", "\"available\":3");
        JsonNode format = request.path("response_format");
        assertThat(format.path("type").asText()).isEqualTo("json_schema");
        assertThat(format.path("json_schema").path("strict").asBoolean()).isTrue();
        JsonNode item = format.path("json_schema").path("schema").path("properties").path("items").path("items");
        assertThat(item.path("additionalProperties").asBoolean(true)).isFalse();
        assertThat(item.path("required")).hasSize(4);
    }

    @Test
    void refusalBecomesRefusal() throws IOException {
        reply(200, completion(null, "stop", "I can't help with that."));
        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).suggest(INPUTS))
                .isInstanceOfSatisfying(ReorderModelException.class,
                        e -> assertThat(e.reason()).isEqualTo(ReorderResult.FallbackReason.REFUSAL));
    }

    @Test
    void cutOffAnswerIsInvalid() throws IOException {
        reply(200, completion("{\"items\":[", "length", null));
        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).suggest(INPUTS))
                .isInstanceOfSatisfying(ReorderModelException.class,
                        e -> assertThat(e.reason()).isEqualTo(ReorderResult.FallbackReason.INVALID_OUTPUT));
    }

    @Test
    void unreadableAnswerIsInvalid() throws IOException {
        reply(200, completion("not json", "stop", null));
        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).suggest(INPUTS))
                .isInstanceOfSatisfying(ReorderModelException.class,
                        e -> assertThat(e.reason()).isEqualTo(ReorderResult.FallbackReason.INVALID_OUTPUT));
    }

    @Test
    void httpErrorReportsStatusAndCodeButNotTheMessage() {
        reply(429, "{\"error\":{\"message\":\"You have no credits remaining.\",\"type\":\"insufficient_quota\",\"code\":\"credit_balance_exhausted\"}}");
        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).suggest(INPUTS))
                .isInstanceOfSatisfying(ReorderModelException.class, e -> {
                    assertThat(e.reason()).isEqualTo(ReorderResult.FallbackReason.API_ERROR);
                    assertThat(e.getMessage()).contains("HTTP 429", "credit_balance_exhausted").doesNotContain("credits remaining");
                });
    }

    @Test
    void slowAnswerTimesOut() throws IOException {
        reply(200, completion("{\"items\":[]}", "stop", null));
        delayMs = 1500;
        assertThatThrownBy(() -> client(Duration.ofMillis(300)).suggest(INPUTS))
                .isInstanceOfSatisfying(ReorderModelException.class,
                        e -> assertThat(e.reason()).isEqualTo(ReorderResult.FallbackReason.TIMEOUT));
    }
}
