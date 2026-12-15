package com.retail.app.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;

/**
 * Asks an OpenAI model for a reorder plan through the Chat Completions API.
 *
 * - Structured outputs (response_format json_schema, strict): the answer must match the
 *   {@link ReorderPlan} schema. The content is checked afterwards by {@link ReorderRules}.
 * - A model refusal, a cut-off answer, an HTTP error or a timeout becomes a {@link ReorderModelException},
 *   so the advisor falls back to the rules.
 */
@Slf4j
public class OpenAiReorderClient implements ReorderModelClient {

    private final HttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();
    private final String apiKey;
    private final String baseUrl;
    private final String model;
    private final String reasoningEffort;
    private final Duration timeout;

    /**
     * @param baseUrl         e.g. https://api.openai.com/v1
     * @param reasoningEffort sent as reasoning_effort when not blank (reasoning models only)
     */
    public OpenAiReorderClient(String apiKey, String baseUrl, String model, String reasoningEffort, Duration timeout) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.model = model;
        this.reasoningEffort = reasoningEffort;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public ReorderPlan suggest(List<ReorderInput> inputs) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                .timeout(timeout)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody(inputs)))
                .build();

        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new ReorderModelException(ReorderResult.FallbackReason.TIMEOUT, "AI cavabı vaxtında gəlmədi.", e);
        } catch (IOException e) {
            throw new ReorderModelException(ReorderResult.FallbackReason.TIMEOUT,
                    "AI xidmətinə qoşulmaq olmadı.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ReorderModelException(ReorderResult.FallbackReason.TIMEOUT, "AI sorğusu dayandırıldı.", e);
        }

        if (response.statusCode() != 200) {
            throw new ReorderModelException(ReorderResult.FallbackReason.API_ERROR,
                    "AI xidməti xəta qaytardı (HTTP " + response.statusCode() + errorCode(response.body()) + ").", null);
        }
        return parse(response.body());
    }

    String requestBody(List<ReorderInput> inputs) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("max_completion_tokens", 8000);
        if (reasoningEffort != null && !reasoningEffort.isBlank()) {
            body.put("reasoning_effort", reasoningEffort);
        }
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", ReorderPrompt.SYSTEM);
        messages.addObject().put("role", "user").put("content", ReorderPrompt.userMessage(inputs));

        ObjectNode format = body.putObject("response_format");
        format.put("type", "json_schema");
        ObjectNode jsonSchema = format.putObject("json_schema");
        jsonSchema.put("name", "reorder_plan");
        jsonSchema.put("strict", true);
        jsonSchema.set("schema", planSchema());
        return body.toString();
    }

    /** JSON schema of {@link ReorderPlan}; strict mode needs every field required and no extra fields. */
    private ObjectNode planSchema() {
        ObjectNode item = mapper.createObjectNode();
        item.put("type", "object");
        item.put("additionalProperties", false);
        item.putArray("required").add("productId").add("quantity").add("priority").add("reason");
        ObjectNode props = item.putObject("properties");
        props.putObject("productId").put("type", "integer")
                .put("description", "productId of the product to reorder, copied exactly from the input");
        props.putObject("quantity").put("type", "integer")
                .put("description", "Number of units to order, a positive whole number");
        ObjectNode priority = props.putObject("priority");
        priority.put("type", "string");
        ArrayNode values = priority.putArray("enum");
        for (ReorderPriority p : ReorderPriority.values()) {
            values.add(p.name());
        }
        props.putObject("reason").put("type", "string")
                .put("description", "One short sentence entirely in Azerbaijani explaining why, citing the numbers");

        ObjectNode schema = mapper.createObjectNode();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.putArray("required").add("items");
        ObjectNode items = schema.putObject("properties").putObject("items");
        items.put("type", "array");
        items.put("description", "Only products that need to be reordered now; empty if none");
        items.set("items", item);
        return schema;
    }

    private ReorderPlan parse(String body) {
        try {
            JsonNode root = mapper.readTree(body);
            JsonNode usage = root.path("usage");
            log.info("OpenAI usage: model {}, input {} tokens, output {} tokens (reasoning {})",
                    root.path("model").asText(model), usage.path("prompt_tokens").asInt(),
                    usage.path("completion_tokens").asInt(),
                    usage.path("completion_tokens_details").path("reasoning_tokens").asInt());
            JsonNode choice = root.path("choices").path(0);
            JsonNode message = choice.path("message");
            if (message.hasNonNull("refusal") && !message.get("refusal").asText().isBlank()) {
                throw new ReorderModelException(ReorderResult.FallbackReason.REFUSAL, "AI sorğunu rədd etdi.", null);
            }
            if ("length".equals(choice.path("finish_reason").asText())) {
                throw new ReorderModelException(ReorderResult.FallbackReason.INVALID_OUTPUT, "AI cavabı yarımçıq qaldı.", null);
            }
            String content = message.path("content").asText("");
            if (content.isBlank()) {
                throw new ReorderModelException(ReorderResult.FallbackReason.INVALID_OUTPUT, "AI cavabında plan yoxdur.", null);
            }
            return mapper.readValue(content, ReorderPlan.class);
        } catch (IOException e) {
            throw new ReorderModelException(ReorderResult.FallbackReason.INVALID_OUTPUT, "AI cavabı oxunmadı.", e);
        }
    }

    /** ", code" from an OpenAI error body, e.g. ", insufficient_quota"; never the message or the key. */
    private String errorCode(String body) {
        try {
            JsonNode error = mapper.readTree(body).path("error");
            String code = error.hasNonNull("code") ? error.get("code").asText() : error.path("type").asText("");
            return code.isBlank() ? "" : ", " + code;
        } catch (IOException e) {
            return "";
        }
    }
}
