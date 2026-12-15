package com.retail.app.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReorderAdvisorTest {

    private static final List<ReorderInput> INPUTS = List.of(
            new ReorderInput(1L, "Unitaz", 3, 0, 5, 2, 9),
            new ReorderInput(2L, "Lavabo", 40, 0, 5, 2, 8),
            new ReorderInput(3L, "Su qızdırıcısı", 10, 0, 2, 8, 10));

    /** Test double that answers with a fixed plan or throws. */
    private record FakeClient(ReorderPlan plan, RuntimeException error) implements ReorderModelClient {
        @Override
        public String model() {
            return "fake-model";
        }

        @Override
        public ReorderPlan suggest(List<ReorderInput> inputs) {
            if (error != null) {
                throw error;
            }
            return plan;
        }
    }

    private static ReorderResult advise(ReorderPlan plan, RuntimeException error) {
        return new ReorderAdvisor(new FakeClient(plan, error)).advise(INPUTS);
    }

    @Test
    void validAiPlanIsUsedAndSortedByPriority() {
        ReorderResult result = advise(new ReorderPlan(List.of(
                new ReorderItem(3L, 12, ReorderPriority.MEDIUM, "Bu həftə 8 satılıb."),
                new ReorderItem(1L, 7, ReorderPriority.HIGH, "Minimumdan aşağıdır."))), null);

        assertThat(result.source()).isEqualTo(ReorderResult.Source.AI);
        assertThat(result.fallbackReason()).isNull();
        assertThat(result.model()).isEqualTo("fake-model");
        assertThat(result.checkErrors()).isEmpty();
        assertThat(result.items()).extracting(ReorderSuggestion::productId).containsExactly(1L, 3L);
        assertThat(result.items().get(0).productName()).isEqualTo("Unitaz");
        assertThat(result.items().get(0).available()).isEqualTo(3);
    }

    @Test
    void noClientUsesTheRules() {
        ReorderResult result = new ReorderAdvisor(null).advise(INPUTS);
        assertThat(result.source()).isEqualTo(ReorderResult.Source.FALLBACK);
        assertThat(result.fallbackReason()).isEqualTo(ReorderResult.FallbackReason.AI_DISABLED);
        assertThat(result.items()).extracting(ReorderSuggestion::productId).contains(1L);
    }

    @Test
    void planThatBreaksARuleFallsBackAndReportsWhy() {
        ReorderResult result = advise(new ReorderPlan(List.of(
                new ReorderItem(1L, 7, ReorderPriority.HIGH, "ok"),
                new ReorderItem(77L, 3, ReorderPriority.LOW, "mövcud olmayan məhsul"))), null);

        assertThat(result.source()).isEqualTo(ReorderResult.Source.FALLBACK);
        assertThat(result.fallbackReason()).isEqualTo(ReorderResult.FallbackReason.INVALID_OUTPUT);
        assertThat(result.checkErrors()).anyMatch(e -> e.contains("77"));
        assertThat(result.items()).extracting(ReorderSuggestion::productId).doesNotContain(77L);
    }

    @Test
    void timeoutFallsBack() {
        ReorderResult result = advise(null, new ReorderModelException(
                ReorderResult.FallbackReason.TIMEOUT, "vaxt bitdi", null));
        assertThat(result.source()).isEqualTo(ReorderResult.Source.FALLBACK);
        assertThat(result.fallbackReason()).isEqualTo(ReorderResult.FallbackReason.TIMEOUT);
        assertThat(result.checkErrors()).containsExactly("vaxt bitdi");
    }

    @Test
    void unexpectedErrorFallsBack() {
        ReorderResult result = advise(null, new IllegalStateException("boom"));
        assertThat(result.source()).isEqualTo(ReorderResult.Source.FALLBACK);
        assertThat(result.fallbackReason()).isEqualTo(ReorderResult.FallbackReason.API_ERROR);
    }
}
