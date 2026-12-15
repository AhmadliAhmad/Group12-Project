package com.retail.app.ai;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReorderRulesTest {

    private static final ReorderInput CRITICAL = new ReorderInput(1L, "Unitaz", 3, 0, 5, 2, 9);
    private static final ReorderInput WELL_STOCKED = new ReorderInput(2L, "Lavabo", 40, 0, 5, 2, 8);
    private static final ReorderInput NO_DEMAND = new ReorderInput(3L, "Yeni model", 2, 0, 0, 0, 0);

    private static final List<ReorderInput> INPUTS = List.of(CRITICAL, WELL_STOCKED, NO_DEMAND);

    @Test
    void criticalMeansAvailableAtOrBelowMinimum() {
        assertThat(ReorderRules.isCritical(CRITICAL)).isTrue();
        assertThat(ReorderRules.isCritical(WELL_STOCKED)).isFalse();
        // reserved units are not sellable
        assertThat(ReorderRules.isCritical(new ReorderInput(4L, "Vanna", 4, 3, 2, 1, 4))).isTrue();
        // no minimum and no sales: nothing to protect
        assertThat(ReorderRules.isCritical(NO_DEMAND)).isFalse();
    }

    @Test
    void validPlanPasses() {
        ReorderPlan plan = new ReorderPlan(List.of(
                new ReorderItem(1L, 8, ReorderPriority.HIGH, "Minimumdan aşağıdır.")));
        assertThat(ReorderRules.validate(plan, INPUTS)).isEmpty();
    }

    @Test
    void emptyPlanFailsWhenACriticalProductIsMissing() {
        assertThat(ReorderRules.validate(new ReorderPlan(List.of()), INPUTS))
                .singleElement().asString().contains("kritik");
    }

    @Test
    void unknownProductIsRejected() {
        ReorderPlan plan = new ReorderPlan(List.of(
                new ReorderItem(1L, 8, ReorderPriority.HIGH, "ok"),
                new ReorderItem(999L, 5, ReorderPriority.LOW, "uydurma")));
        assertThat(ReorderRules.validate(plan, INPUTS)).anyMatch(e -> e.contains("999"));
    }

    @Test
    void quantityOutsideLimitsIsRejected() {
        int max = ReorderRules.maxQuantity(CRITICAL);
        assertThat(ReorderRules.validate(new ReorderPlan(List.of(
                new ReorderItem(1L, max + 1, ReorderPriority.HIGH, "çox"))), INPUTS)).isNotEmpty();
        assertThat(ReorderRules.validate(new ReorderPlan(List.of(
                new ReorderItem(1L, 0, ReorderPriority.HIGH, "sıfır"))), INPUTS)).isNotEmpty();
        assertThat(ReorderRules.validate(new ReorderPlan(List.of(
                new ReorderItem(1L, max, ReorderPriority.HIGH, "limitdə"))), INPUTS)).isEmpty();
    }

    @Test
    void duplicatesMissingPriorityAndBlankReasonAreRejected() {
        ReorderPlan plan = new ReorderPlan(List.of(
                new ReorderItem(1L, 5, ReorderPriority.HIGH, "ok"),
                new ReorderItem(1L, 5, null, " ")));
        List<String> errors = ReorderRules.validate(plan, INPUTS);
        assertThat(errors).anyMatch(e -> e.contains("bir neçə dəfə"));
        assertThat(errors).anyMatch(e -> e.contains("prioritet"));
        assertThat(errors).anyMatch(e -> e.contains("səbəb"));
    }

    @Test
    void missingListIsRejected() {
        assertThat(ReorderRules.validate(null, INPUTS)).isNotEmpty();
        assertThat(ReorderRules.validate(new ReorderPlan(null), INPUTS)).isNotEmpty();
    }

    @Test
    void fallbackOrdersCriticalProductsAndSkipsWellStockedOnes() {
        ReorderPlan plan = ReorderRules.fallbackPlan(INPUTS);
        assertThat(plan.items()).extracting(ReorderItem::productId).containsExactly(1L);
        ReorderItem item = plan.items().get(0);
        // 14 days of 0.3/day = 5 units, plus minimum 5, minus 3 available = 7
        assertThat(item.quantity()).isEqualTo(7);
        assertThat(item.priority()).isEqualTo(ReorderPriority.HIGH);
    }

    @Test
    void fallbackAlwaysPassesTheChecks() {
        List<ReorderInput> inputs = List.of(
                CRITICAL, WELL_STOCKED, NO_DEMAND,
                new ReorderInput(10L, "Boş", 0, 0, 0, 0, 0),
                new ReorderInput(11L, "Tam minimumda", 5, 0, 5, 0, 0),
                new ReorderInput(12L, "Çox satılan", 6, 0, 3, 4, 15),
                new ReorderInput(13L, "Mənfi rezerv", 1, 3, 1, 1, 2),
                new ReorderInput(14L, "Böyük minimum", 50, 0, 100, 60, 300));
        assertThat(ReorderRules.validate(ReorderRules.fallbackPlan(inputs), inputs)).isEmpty();
    }
}
