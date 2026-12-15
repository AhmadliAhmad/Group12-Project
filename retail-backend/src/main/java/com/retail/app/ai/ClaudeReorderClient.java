package com.retail.app.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.GatewayTimeoutException;
import com.anthropic.errors.RequestTimeoutException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;

import java.util.List;

/**
 * Asks Claude for a reorder plan.
 *
 * - Structured outputs: the answer must match the {@link ReorderPlan} JSON schema, so it always parses.
 * - The content (product ids, quantities, critical products) is checked afterwards by {@link ReorderRules}.
 * - Server-side fallbacks: if the model declines, the API retries on another model by itself.
 * - Low effort keeps the answer fast enough for an interactive page.
 */
public class ClaudeReorderClient implements ReorderModelClient {


    private final AnthropicClient client;
    private final String model;
    private final BetaOutputConfig.Effort effort;

    public ClaudeReorderClient(AnthropicClient client, String model, String effort) {
        this.client = client;
        this.model = model;
        this.effort = BetaOutputConfig.Effort.of(effort);
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public ReorderPlan suggest(List<ReorderInput> inputs) {
        StructuredMessageCreateParams<ReorderPlan> params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .outputConfig(ReorderPlan.class, effort)
                .system(ReorderPrompt.SYSTEM)
                .addUserMessage(ReorderPrompt.userMessage(inputs))
                .build();

        StructuredMessage<ReorderPlan> response;
        try {
            response = client.beta().messages().create(params);
        } catch (RequestTimeoutException | GatewayTimeoutException e) {
            throw new ReorderModelException(ReorderResult.FallbackReason.TIMEOUT, "AI cavabı vaxtında gəlmədi.", e);
        } catch (AnthropicServiceException e) {
            throw new ReorderModelException(ReorderResult.FallbackReason.API_ERROR,
                    "AI xidməti xəta qaytardı (HTTP " + e.statusCode() + ").", e);
        } catch (AnthropicIoException e) {
            throw new ReorderModelException(ReorderResult.FallbackReason.TIMEOUT,
                    "AI xidmətinə qoşulmaq olmadı və ya vaxt bitdi.", e);
        }

        if (response.stopReason().map(BetaStopReason.REFUSAL::equals).orElse(false)) {
            throw new ReorderModelException(ReorderResult.FallbackReason.REFUSAL, "AI sorğunu rədd etdi.", null);
        }
        if (response.stopReason().map(BetaStopReason.MAX_TOKENS::equals).orElse(false)) {
            throw new ReorderModelException(ReorderResult.FallbackReason.INVALID_OUTPUT, "AI cavabı yarımçıq qaldı.", null);
        }

        try {
            return response.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(textBlock -> textBlock.text())
                    .findFirst()
                    .orElseThrow(() -> new ReorderModelException(
                            ReorderResult.FallbackReason.INVALID_OUTPUT, "AI cavabında plan yoxdur.", null));
        } catch (AnthropicInvalidDataException e) {
            throw new ReorderModelException(ReorderResult.FallbackReason.INVALID_OUTPUT, "AI cavabı oxunmadı.", e);
        }
    }
}
