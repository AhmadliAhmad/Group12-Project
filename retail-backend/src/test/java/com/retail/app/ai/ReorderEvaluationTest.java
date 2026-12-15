package com.retail.app.ai;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Measures the AI reorder advisor on a fixed test set (src/test/resources/ai-eval/reorder-cases.json).
 *
 * - {@link #testSetIsConsistentAndBaselineIsKnown()} always runs: it checks the test set and the
 *   rule-only baseline, without calling any API.
 * - {@link #evaluateModel()} asks the AI for every case. It runs only when AI_EVAL=true and an API key
 *   is set (OPENAI_API_KEY, or ANTHROPIC_API_KEY), and writes target/ai-eval/report.md:
 *
 *   AI_EVAL=true OPENAI_API_KEY=... ./mvnw test -Dtest=ReorderEvaluationTest
 *
 *   Optional: AI_EVAL_RUNS (repeat each case, default 1), OPENAI_MODEL, OPENAI_REASONING_EFFORT,
 *   ANTHROPIC_MODEL, ANTHROPIC_EFFORT, AI_TIMEOUT_SECONDS.
 */
class ReorderEvaluationTest {

    record EvalProduct(Long productId, String name, int stock, int reserved, int minStock, int sold7, int sold30,
                       boolean expectReorder, String note) {
        ReorderInput toInput() {
            return new ReorderInput(productId, name, stock, reserved, minStock, sold7, sold30);
        }
    }

    record EvalCase(String id, String title, List<EvalProduct> products) {
        List<ReorderInput> inputs() {
            return products.stream().map(EvalProduct::toInput).toList();
        }
    }

    record EvalSet(String description, List<EvalCase> cases) {
    }

    /** Outcome of one case run. */
    record Run(EvalCase evalCase, ReorderResult result, List<String> wrongDecisions) {
    }

    static EvalSet loadTestSet() throws IOException {
        try (InputStream in = ReorderEvaluationTest.class.getResourceAsStream("/ai-eval/reorder-cases.json")) {
            return new ObjectMapper()
                    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                    .readValue(in, EvalSet.class);
        }
    }

    static List<String> wrongDecisions(EvalCase evalCase, Set<Long> reordered) {
        return evalCase.products().stream()
                .filter(p -> p.expectReorder() != reordered.contains(p.productId()))
                .map(p -> p.name() + " (gözlənilən: " + (p.expectReorder() ? "sifariş" : "sifariş yox") + ")")
                .toList();
    }

    static int decisionCount(EvalSet set) {
        return set.cases().stream().mapToInt(c -> c.products().size()).sum();
    }

    @Test
    void testSetIsConsistentAndBaselineIsKnown() throws IOException {
        EvalSet set = loadTestSet();
        assertThat(set.cases()).hasSize(12);
        assertThat(decisionCount(set)).isEqualTo(37);

        int correct = 0;
        for (EvalCase c : set.cases()) {
            ReorderPlan plan = ReorderRules.fallbackPlan(c.inputs());
            // the fallback must always pass the same checks as the AI
            assertThat(ReorderRules.validate(plan, c.inputs())).as(c.id()).isEmpty();
            Set<Long> reordered = plan.items().stream().map(ReorderItem::productId).collect(Collectors.toSet());
            correct += c.products().size() - wrongDecisions(c, reordered).size();
            // every critical product is labelled "reorder"
            c.products().stream()
                    .filter(p -> ReorderRules.isCritical(p.toInput()))
                    .forEach(p -> assertThat(p.expectReorder()).as(p.name()).isTrue());
        }
        // The 30-day-average rules miss the 5 trend cases (4 spikes, 1 product that stopped selling).
        assertThat(correct).isEqualTo(32);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "AI_EVAL", matches = "true")
    void evaluateModel() throws IOException {
        Duration timeout = Duration.ofSeconds(Long.parseLong(env("AI_TIMEOUT_SECONDS", "20")));
        int repeats = Integer.parseInt(env("AI_EVAL_RUNS", "1"));

        ReorderModelClient client;
        String effort;
        if (!env("OPENAI_API_KEY", "").isEmpty()) {
            effort = env("OPENAI_REASONING_EFFORT", "low");
            client = new OpenAiReorderClient(env("OPENAI_API_KEY", ""),
                    env("OPENAI_BASE_URL", "https://api.openai.com/v1"),
                    env("OPENAI_MODEL", "gpt-5.4-mini"), effort, timeout);
        } else {
            assumeTrue(!env("ANTHROPIC_API_KEY", "").isEmpty(), "Set OPENAI_API_KEY or ANTHROPIC_API_KEY");
            effort = env("ANTHROPIC_EFFORT", "low");
            client = AiConfig.claude(env("ANTHROPIC_API_KEY", ""), env("ANTHROPIC_BASE_URL", ""),
                    env("ANTHROPIC_MODEL", "claude-opus-5-5"), effort, timeout);
        }
        String model = client.model();
        ReorderAdvisor advisor = new ReorderAdvisor(client);

        EvalSet set = loadTestSet();
        List<Run> runs = new ArrayList<>();
        for (int r = 0; r < repeats; r++) {
            for (EvalCase c : set.cases()) {
                ReorderResult result = advisor.advise(c.inputs());
                Set<Long> reordered = result.items().stream()
                        .map(ReorderSuggestion::productId).collect(Collectors.toSet());
                runs.add(new Run(c, result, wrongDecisions(c, reordered)));
                System.out.printf("%s %-8s %6d ms  wrong=%s%n", c.id(), result.source(), result.latencyMs(),
                        runs.get(runs.size() - 1).wrongDecisions());
            }
        }

        String report = report(set, runs, model, effort, repeats);
        Path out = Path.of("target", "ai-eval", "report.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report);
        System.out.println(report);
        System.out.println("Report written to " + out.toAbsolutePath());

        assertThat(runs).isNotEmpty();
    }

    private static String report(EvalSet set, List<Run> runs, String model, String effort, int repeats) {
        int decisionsPerRun = decisionCount(set);
        int totalDecisions = decisionsPerRun * repeats;
        long wrongAll = runs.stream().mapToLong(r -> r.wrongDecisions().size()).sum();

        List<Run> accepted = runs.stream().filter(r -> r.result().source() == ReorderResult.Source.AI).toList();
        long acceptedDecisions = accepted.stream().mapToLong(r -> r.evalCase().products().size()).sum();
        long wrongAccepted = accepted.stream().mapToLong(r -> r.wrongDecisions().size()).sum();

        Map<ReorderResult.FallbackReason, Long> fallbacks = new EnumMap<>(ReorderResult.FallbackReason.class);
        runs.stream().filter(r -> r.result().source() == ReorderResult.Source.FALLBACK)
                .forEach(r -> fallbacks.merge(r.result().fallbackReason(), 1L, Long::sum));

        int baselineCorrect = 0;
        for (EvalCase c : set.cases()) {
            Set<Long> reordered = ReorderRules.fallbackPlan(c.inputs()).items().stream()
                    .map(ReorderItem::productId).collect(Collectors.toSet());
            baselineCorrect += c.products().size() - wrongDecisions(c, reordered).size();
        }

        List<Long> latencies = runs.stream().map(r -> r.result().latencyMs()).sorted().toList();
        double avg = latencies.stream().mapToLong(Long::longValue).average().orElse(0);

        StringBuilder sb = new StringBuilder();
        sb.append("# AI reorder advisor: evaluation report\n\n");
        sb.append("- Date: ").append(LocalDateTime.now().withNano(0)).append('\n');
        sb.append("- Model: `").append(model).append("`, effort `").append(effort).append("`\n");
        sb.append("- Test set: ").append(set.cases().size()).append(" branch snapshots, ")
                .append(decisionsPerRun).append(" reorder decisions; each case run ").append(repeats)
                .append(" time(s), ").append(runs.size()).append(" API calls in total\n\n");

        sb.append("| Metric | Value |\n|---|---|\n");
        sb.append(row("Decision accuracy, what the user sees (AI, or fallback when it was used)",
                pct(totalDecisions - wrongAll, totalDecisions)));
        sb.append(row("Decision accuracy of accepted AI answers",
                acceptedDecisions == 0 ? "n/a" : pct(acceptedDecisions - wrongAccepted, acceptedDecisions)));
        sb.append(row("Rule-only baseline accuracy (30-day average)", pct(baselineCorrect, decisionsPerRun)));
        sb.append(row("AI answers that passed all checks", pct(accepted.size(), runs.size())));
        sb.append(row("Fallback rate", pct(runs.size() - accepted.size(), runs.size())));
        fallbacks.forEach((reason, count) -> sb.append(row("  fallback: " + reason, String.valueOf(count))));
        sb.append(row("Response time, average", String.format(Locale.ROOT, "%.0f ms", avg)));
        sb.append(row("Response time, p50", percentile(latencies, 50) + " ms"));
        sb.append(row("Response time, p95", percentile(latencies, 95) + " ms"));
        sb.append(row("Response time, max", latencies.get(latencies.size() - 1) + " ms"));

        sb.append("\n## Per case\n\n| Case | Source | Time | Wrong decisions | Check errors |\n|---|---|---|---|---|\n");
        for (Run r : runs) {
            sb.append("| ").append(r.evalCase().id()).append(' ').append(r.evalCase().title())
                    .append(" | ").append(r.result().source())
                    .append(r.result().fallbackReason() == null ? "" : " (" + r.result().fallbackReason() + ")")
                    .append(" | ").append(r.result().latencyMs()).append(" ms | ")
                    .append(r.wrongDecisions().isEmpty() ? "none" : String.join("; ", r.wrongDecisions()))
                    .append(" | ").append(r.result().checkErrors().isEmpty() ? "" : String.join("; ", r.result().checkErrors()))
                    .append(" |\n");
        }
        return sb.toString();
    }

    private static String row(String name, String value) {
        return "| " + name + " | " + value + " |\n";
    }

    private static String pct(long part, long whole) {
        return String.format(Locale.ROOT, "%.1f%% (%d/%d)", 100.0 * part / whole, part, whole);
    }

    private static long percentile(List<Long> sorted, int p) {
        int index = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
