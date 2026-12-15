package com.retail.app.ai;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Business rules for reordering, shared by the output check and the rule-based fallback.
 *
 * Policy: after a delivery the branch should hold enough stock for {@link #COVER_DAYS} days of sales
 * on top of the product's minimum stock. A product is "critical" when what can still be sold is at or
 * below its minimum stock; a critical product must always be reordered.
 */
public final class ReorderRules {

    /** Days of sales a delivery should cover. */
    public static final int COVER_DAYS = 14;
    /** Longest accepted reason text. */
    public static final int MAX_REASON_LENGTH = 300;

    private ReorderRules() {
    }

    /** At or below minimum stock (and the product is actually stocked or selling). */
    public static boolean isCritical(ReorderInput p) {
        return p.available() <= p.minStock() && (p.minStock() > 0 || p.sold30() > 0);
    }

    /**
     * Largest order the check accepts for a product: three times the expected monthly sales
     * (using the faster of the 7-day and 30-day pace) plus twice the minimum stock, and never below 10.
     * It is generous on purpose: it only catches answers that are clearly wrong, such as 1000 units of a
     * product that sells 2 a month.
     */
    public static int maxQuantity(ReorderInput p) {
        int monthlyPace = Math.max(p.sold30(), (int) Math.ceil(p.sold7() * 30.0 / 7.0));
        return Math.max(10, 3 * monthlyPace + 2 * p.minStock());
    }

    /**
     * Checks a plan against the inputs it was made for.
     *
     * @return one message per broken rule; empty when the plan is acceptable
     */
    public static List<String> validate(ReorderPlan plan, List<ReorderInput> inputs) {
        List<String> errors = new ArrayList<>();
        if (plan == null || plan.items() == null) {
            errors.add("Cavabda məhsul siyahısı yoxdur.");
            return errors;
        }

        Map<Long, ReorderInput> byId = inputs.stream()
                .collect(Collectors.toMap(ReorderInput::productId, Function.identity(), (a, b) -> a));
        Set<Long> seen = new HashSet<>();

        for (ReorderItem item : plan.items()) {
            if (item == null || item.productId() == null) {
                errors.add("Məhsul ID-si olmayan sətir var.");
                continue;
            }
            ReorderInput product = byId.get(item.productId());
            if (product == null) {
                errors.add("Naməlum məhsul ID-si: " + item.productId() + ".");
                continue;
            }
            if (!seen.add(item.productId())) {
                errors.add(product.name() + ": siyahıda bir neçə dəfə var.");
            }
            if (item.quantity() == null || item.quantity() < 1) {
                errors.add(product.name() + ": miqdar ən azı 1 olmalıdır (" + item.quantity() + ").");
            } else if (item.quantity() > maxQuantity(product)) {
                errors.add(product.name() + ": miqdar " + item.quantity() + " limiti (" + maxQuantity(product) + ") aşır.");
            }
            if (item.priority() == null) {
                errors.add(product.name() + ": prioritet yoxdur.");
            }
            if (item.reason() == null || item.reason().isBlank()) {
                errors.add(product.name() + ": səbəb yazılmayıb.");
            } else if (item.reason().length() > MAX_REASON_LENGTH) {
                errors.add(product.name() + ": səbəb çox uzundur.");
            }
        }

        for (ReorderInput p : inputs) {
            if (isCritical(p) && !seen.contains(p.productId())) {
                errors.add(p.name() + ": kritik həddədir, amma siyahıda yoxdur.");
            }
        }
        return errors;
    }

    /**
     * Rule-based plan used whenever the AI answer is missing or rejected.
     *
     * It uses only the 30-day average: order enough to cover {@link #COVER_DAYS} days plus the minimum
     * stock, for products that are critical or would run out within that time.
     */
    public static ReorderPlan fallbackPlan(List<ReorderInput> inputs) {
        List<ReorderItem> items = new ArrayList<>();
        for (ReorderInput p : inputs) {
            double dailyDemand = p.sold30() / 30.0;
            int available = p.available();
            int target = (int) Math.ceil(dailyDemand * COVER_DAYS) + p.minStock();
            int need = target - available;
            boolean critical = isCritical(p);
            double daysOfCover = dailyDemand > 0 ? available / dailyDemand : Double.POSITIVE_INFINITY;

            int quantity;
            if (critical) {
                quantity = Math.max(need, p.minStock() - available + 1);
            } else if (need > 0 && daysOfCover < COVER_DAYS) {
                quantity = need;
            } else {
                continue;
            }
            quantity = Math.min(Math.max(quantity, 1), maxQuantity(p));

            ReorderPriority priority = critical || daysOfCover < 7 ? ReorderPriority.HIGH : ReorderPriority.MEDIUM;
            String reason = "Satıla bilən " + available + " əd., minimum " + p.minStock()
                    + ", son 30 gündə " + p.sold30() + " satış (gündə ~" + String.format(Locale.ROOT, "%.1f", dailyDemand) + ").";
            items.add(new ReorderItem(p.productId(), quantity, priority, reason));
        }
        return new ReorderPlan(items);
    }
}
