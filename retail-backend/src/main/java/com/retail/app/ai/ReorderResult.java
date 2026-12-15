package com.retail.app.ai;

import java.time.LocalDateTime;
import java.util.List;

/**
 * What the advisor returns.
 *
 * @param source         AI when Claude's plan passed every check, FALLBACK when the rule-based plan was used
 * @param fallbackReason why the fallback was used (null for AI)
 * @param model          model id that was asked (null when no call was made)
 * @param latencyMs      time spent producing the result, including a failed model call
 * @param checkErrors    rule violations found in the model's output (empty when it passed)
 */
public record ReorderResult(
        Source source,
        FallbackReason fallbackReason,
        String model,
        long latencyMs,
        Long storeId,
        String storeName,
        LocalDateTime generatedAt,
        int productsChecked,
        List<ReorderSuggestion> items,
        List<String> checkErrors) {

    public enum Source { AI, FALLBACK }

    public enum FallbackReason {
        /** No ANTHROPIC_API_KEY configured, or the AI is switched off. */
        AI_DISABLED,
        /** The request took longer than the configured timeout, or the network failed. */
        TIMEOUT,
        /** The API returned an error (auth, rate limit, overload, ...). */
        API_ERROR,
        /** The model declined the request. */
        REFUSAL,
        /** The model answered, but its plan broke one of the business rules. */
        INVALID_OUTPUT
    }

    public ReorderResult withStore(Long id, String name) {
        return new ReorderResult(source, fallbackReason, model, latencyMs, id, name, generatedAt,
                productsChecked, items, checkErrors);
    }
}
