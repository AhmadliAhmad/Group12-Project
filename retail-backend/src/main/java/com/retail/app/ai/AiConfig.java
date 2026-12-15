package com.retail.app.ai;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Wires the reorder advisor to an AI provider. API keys are read only on the server and never sent
 * to the browser.
 *
 * app.ai.provider:
 *   auto      (default) OpenAI if OPENAI_API_KEY is set, otherwise Claude if ANTHROPIC_API_KEY is set,
 *             otherwise rule-based suggestions only
 *   openai    / anthropic: use that provider (rules only if its key is missing)
 */
@Slf4j
@Configuration
public class AiConfig {

    @Bean
    public ReorderAdvisor reorderAdvisor(
            @Value("${app.ai.enabled:true}") boolean enabled,
            @Value("${app.ai.provider:auto}") String provider,
            @Value("${app.ai.timeout-seconds:20}") long timeoutSeconds,
            @Value("${app.ai.openai.api-key:}") String openAiKey,
            @Value("${app.ai.openai.base-url:https://api.openai.com/v1}") String openAiBaseUrl,
            @Value("${app.ai.openai.model:gpt-5.4-mini}") String openAiModel,
            @Value("${app.ai.openai.reasoning-effort:low}") String openAiEffort,
            @Value("${app.ai.anthropic.api-key:}") String anthropicKey,
            @Value("${app.ai.anthropic.base-url:}") String anthropicBaseUrl,
            @Value("${app.ai.anthropic.model:claude-opus-5-5}") String anthropicModel,
            @Value("${app.ai.anthropic.effort:low}") String anthropicEffort) {

        Duration timeout = Duration.ofSeconds(timeoutSeconds);
        String chosen = !enabled ? "none" : switch (provider.trim().toLowerCase()) {
            case "openai" -> has(openAiKey) ? "openai" : "none";
            case "anthropic", "claude" -> has(anthropicKey) ? "anthropic" : "none";
            default -> has(openAiKey) ? "openai" : has(anthropicKey) ? "anthropic" : "none";
        };

        ReorderModelClient client = switch (chosen) {
            case "openai" -> new OpenAiReorderClient(openAiKey, openAiBaseUrl, openAiModel, openAiEffort, timeout);
            case "anthropic" -> claude(anthropicKey, anthropicBaseUrl, anthropicModel, anthropicEffort, timeout);
            default -> null;
        };

        if (client == null) {
            log.info("AI reorder advisor: no API key or disabled, using rule-based suggestions only.");
        } else {
            log.info("AI reorder advisor: provider {}, model {}, timeout {}s.", chosen, client.model(), timeoutSeconds);
        }
        return new ReorderAdvisor(client);
    }

    static ClaudeReorderClient claude(String apiKey, String baseUrl, String model, String effort, Duration timeout) {
        AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
                .apiKey(apiKey)
                .timeout(timeout)
                .maxRetries(1);
        if (has(baseUrl)) {
            builder.baseUrl(baseUrl);
        }
        return new ClaudeReorderClient(builder.build(), model, effort);
    }

    private static boolean has(String value) {
        return value != null && !value.isBlank();
    }
}
