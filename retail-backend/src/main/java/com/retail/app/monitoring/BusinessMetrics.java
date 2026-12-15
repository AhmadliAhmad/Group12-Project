package com.retail.app.monitoring;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.MultiGauge;
import io.micrometer.core.instrument.Tags;
import jakarta.persistence.EntityManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Business metrics for monitoring, read from the database so they survive restarts. Refreshed every
 * 15 seconds, per branch (tag "store"):
 *
 * - retail_stock_below_min_products: products whose available units (stock - reserved) are at or
 *   below their minimum stock level
 * - retail_sales_today_count / retail_sales_today_amount: sales made today (returns and cancelled
 *   sales left out)
 * - retail_returns_today_count: return receipts made today
 */
@Slf4j
@Component
@EnableScheduling
public class BusinessMetrics {

    private final EntityManager entityManager;
    private final MultiGauge belowMin;
    private final MultiGauge salesCount;
    private final MultiGauge salesAmount;
    private final MultiGauge returnsCount;

    public BusinessMetrics(EntityManager entityManager, MeterRegistry registry) {
        this.entityManager = entityManager;
        this.belowMin = MultiGauge.builder("retail.stock.below.min.products")
                .description("Products at or below their minimum stock level, per branch")
                .register(registry);
        this.salesCount = MultiGauge.builder("retail.sales.today.count")
                .description("Sales made today, per branch (returns and cancelled sales excluded)")
                .register(registry);
        this.salesAmount = MultiGauge.builder("retail.sales.today.amount")
                .description("Total amount of today's sales in AZN, per branch")
                .baseUnit("azn")
                .register(registry);
        this.returnsCount = MultiGauge.builder("retail.returns.today.count")
                .description("Return receipts made today, per branch")
                .register(registry);
    }

    @Scheduled(initialDelay = 5_000, fixedDelay = 15_000)
    @Transactional(readOnly = true)
    public void refresh() {
        try {
            List<Object[]> stores = entityManager.createQuery(
                    "SELECT s.id, s.name FROM Store s", Object[].class).getResultList();

            List<Object[]> below = entityManager.createQuery(
                    "SELECT p.store.id, COUNT(p) FROM Product p "
                            + "WHERE p.minStockAlert > 0 "
                            + "AND COALESCE(p.stockQuantity, 0) - COALESCE(p.reservedQuantity, 0) <= p.minStockAlert "
                            + "GROUP BY p.store.id", Object[].class).getResultList();

            LocalDateTime today = LocalDate.now().atStartOfDay();
            List<Object[]> sales = entityManager.createQuery(
                    "SELECT h.store.id, COUNT(h), COALESCE(SUM(h.totalAmount), 0) FROM SaleHeader h "
                            + "WHERE h.date >= :today AND h.status <> com.retail.app.model.enums.SaleStatus.RETURNED "
                            + "GROUP BY h.store.id", Object[].class)
                    .setParameter("today", today).getResultList();
            List<Object[]> returns = entityManager.createQuery(
                    "SELECT h.store.id, COUNT(h) FROM SaleHeader h "
                            + "WHERE h.date >= :today AND h.receiptCode LIKE 'R-%' "
                            + "GROUP BY h.store.id", Object[].class)
                    .setParameter("today", today).getResultList();

            List<MultiGauge.Row<?>> belowRows = new ArrayList<>();
            List<MultiGauge.Row<?>> countRows = new ArrayList<>();
            List<MultiGauge.Row<?>> amountRows = new ArrayList<>();
            List<MultiGauge.Row<?>> returnRows = new ArrayList<>();
            for (Object[] store : stores) {
                Long id = (Long) store[0];
                Tags tags = Tags.of("store_id", String.valueOf(id), "store", String.valueOf(store[1]));
                belowRows.add(MultiGauge.Row.of(tags, number(below, id, 1)));
                countRows.add(MultiGauge.Row.of(tags, number(sales, id, 1)));
                amountRows.add(MultiGauge.Row.of(tags, number(sales, id, 2)));
                returnRows.add(MultiGauge.Row.of(tags, number(returns, id, 1)));
            }
            belowMin.register(belowRows, true);
            salesCount.register(countRows, true);
            salesAmount.register(amountRows, true);
            returnsCount.register(returnRows, true);
        } catch (RuntimeException e) {
            // Keep the last values; a failing database shows up in the HTTP error-rate alert.
            log.warn("Business metrics refresh failed: {}", e.getMessage());
        }
    }

    private static double number(List<Object[]> rows, Long storeId, int column) {
        for (Object[] row : rows) {
            if (storeId.equals(row[0])) {
                Object value = row[column];
                if (value instanceof BigDecimal decimal) {
                    return decimal.doubleValue();
                }
                return value == null ? 0 : ((Number) value).doubleValue();
            }
        }
        return 0;
    }
}
