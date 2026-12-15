package com.retail.app.ai;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The reorder pipeline: ask the model, check its answer against {@link ReorderRules}, and fall back to the
 * rule-based plan when the model is off, fails, times out or breaks a rule.
 *
 * Plain Java with no Spring or database dependency, so the same pipeline runs in the app and in the
 * offline evaluation.
 */
public class ReorderAdvisor {

    private final ReorderModelClient client;

    /** @param client the model client, or null when the AI is not configured */
    public ReorderAdvisor(ReorderModelClient client) {
        this.client = client;
    }

    public boolean aiEnabled() {
        return client != null;
    }

    public ReorderResult advise(List<ReorderInput> inputs) {
        long start = System.nanoTime();

        if (client == null) {
            return fallback(inputs, ReorderResult.FallbackReason.AI_DISABLED, null, start, List.of());
        }

        ReorderPlan plan;
        try {
            plan = client.suggest(inputs);
        } catch (ReorderModelException e) {
            return fallback(inputs, e.reason(), client.model(), start, List.of(e.getMessage()));
        } catch (RuntimeException e) {
            return fallback(inputs, ReorderResult.FallbackReason.API_ERROR, client.model(), start,
                    List.of("Gözlənilməz xəta: " + e.getClass().getSimpleName()));
        }

        List<String> errors = ReorderRules.validate(plan, inputs);
        if (!errors.isEmpty()) {
            return fallback(inputs, ReorderResult.FallbackReason.INVALID_OUTPUT, client.model(), start, errors);
        }
        return build(ReorderResult.Source.AI, null, client.model(), plan, inputs, start, List.of());
    }

    private ReorderResult fallback(List<ReorderInput> inputs, ReorderResult.FallbackReason reason,
                                   String model, long start, List<String> errors) {
        return build(ReorderResult.Source.FALLBACK, reason, model, ReorderRules.fallbackPlan(inputs), inputs, start, errors);
    }

    private ReorderResult build(ReorderResult.Source source, ReorderResult.FallbackReason reason, String model,
                                ReorderPlan plan, List<ReorderInput> inputs, long start, List<String> errors) {
        Map<Long, ReorderInput> byId = inputs.stream()
                .collect(Collectors.toMap(ReorderInput::productId, Function.identity(), (a, b) -> a));

        List<ReorderSuggestion> items = plan.items().stream()
                .map(item -> {
                    ReorderInput p = byId.get(item.productId());
                    return new ReorderSuggestion(p.productId(), p.name(), p.stock(), p.reserved(), p.available(),
                            p.minStock(), p.sold7(), p.sold30(), item.quantity(), item.priority(), item.reason());
                })
                .sorted(Comparator.comparing(ReorderSuggestion::priority)
                        .thenComparing(ReorderSuggestion::productName, String.CASE_INSENSITIVE_ORDER))
                .toList();

        long latencyMs = (System.nanoTime() - start) / 1_000_000;
        return new ReorderResult(source, reason, model, latencyMs, null, null, LocalDateTime.now(),
                inputs.size(), items, errors);
    }
}
