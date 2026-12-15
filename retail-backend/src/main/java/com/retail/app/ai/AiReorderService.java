package com.retail.app.ai;

import com.retail.app.model.Product;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.SaleStatus;
import com.retail.app.repository.ProductRepository;
import com.retail.app.repository.SaleDetailRepository;
import com.retail.app.repository.StoreRepository;
import com.retail.app.service.SecurityUtils;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Use case "AI reorder suggestions": a branch manager asks which products to reorder.
 *
 * Builds a snapshot of the branch's products and sales, runs it through {@link ReorderAdvisor}
 * and records metrics for monitoring (request count by source and fallback reason, and latency).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiReorderService {

    private final ReorderAdvisor advisor;
    private final ProductRepository productRepository;
    private final SaleDetailRepository saleDetailRepository;
    private final StoreRepository storeRepository;
    private final SecurityUtils securityUtils;
    private final MeterRegistry meterRegistry;

    public boolean aiEnabled() {
        return advisor.aiEnabled();
    }

    public ReorderResult suggest(Long storeId) {
        Store store = resolveStore(securityUtils.getCurrentUser(), storeId);
        List<ReorderInput> inputs = buildInputs(store.getId());

        ReorderResult result = advisor.advise(inputs).withStore(store.getId(), store.getName());
        record(result);
        if (result.source() == ReorderResult.Source.FALLBACK) {
            log.warn("AI reorder fallback for store {}: {} {}", store.getId(), result.fallbackReason(), result.checkErrors());
        }
        return result;
    }

    List<ReorderInput> buildInputs(Long storeId) {
        LocalDateTime now = LocalDateTime.now();
        Map<Long, Integer> sold7 = soldSince(storeId, now.minusDays(7));
        Map<Long, Integer> sold30 = soldSince(storeId, now.minusDays(30));

        return productRepository.findAllByStoreId(storeId).stream()
                .map(p -> toInput(p, sold7.getOrDefault(p.getId(), 0), sold30.getOrDefault(p.getId(), 0)))
                .toList();
    }

    private Map<Long, Integer> soldSince(Long storeId, LocalDateTime since) {
        Map<Long, Integer> result = new HashMap<>();
        for (Object[] row : saleDetailRepository.sumNetSoldByProductSince(storeId, since, SaleStatus.RETURNED)) {
            long quantity = row[1] == null ? 0 : ((Number) row[1]).longValue();
            result.put((Long) row[0], (int) Math.max(0, quantity));
        }
        return result;
    }

    private static ReorderInput toInput(Product p, int sold7, int sold30) {
        return new ReorderInput(
                p.getId(),
                p.getName(),
                nz(p.getStockQuantity()),
                nz(p.getReservedQuantity()),
                nz(p.getMinStockAlert()),
                sold7,
                sold30);
    }

    private static int nz(Integer value) {
        return value == null ? 0 : value;
    }

    private void record(ReorderResult result) {
        String source = result.source().name().toLowerCase();
        String reason = result.fallbackReason() == null ? "none" : result.fallbackReason().name().toLowerCase();
        Counter.builder("retail.ai.reorder.requests")
                .description("AI reorder suggestion requests by result source and fallback reason")
                .tag("source", source)
                .tag("reason", reason)
                .register(meterRegistry)
                .increment();
        Timer.builder("retail.ai.reorder.latency")
                .description("Time to produce reorder suggestions, including a failed AI call")
                .tag("source", source)
                .register(meterRegistry)
                .record(result.latencyMs(), TimeUnit.MILLISECONDS);
    }

    // ADMIN: istənilən filial; MANAGER və MUDUR: yalnız öz filialı; SELLER: icazə yoxdur.
    private Store resolveStore(User user, Long storeId) {
        if (user.getRole() == Role.ADMIN) {
            if (storeId != null) {
                return storeRepository.findById(storeId)
                        .orElseThrow(() -> new RuntimeException("Filial tapılmadı!"));
            }
            if (user.getStore() == null) {
                throw new RuntimeException("Filial seçilməlidir!");
            }
            return user.getStore();
        }
        if (user.getRole() == Role.MANAGER || user.getRole() == Role.MUDUR) {
            if (user.getStore() == null) {
                throw new RuntimeException("Siz heç bir filiala təhkim olunmamısınız!");
            }
            if (storeId != null && !storeId.equals(user.getStore().getId())) {
                throw new RuntimeException("Yalnız öz filialınız üçün tövsiyə ala bilərsiniz!");
            }
            return user.getStore();
        }
        throw new RuntimeException("Səlahiyyətiniz yoxdur! AI sifariş tövsiyəsi Admin, Menecer və Müdür üçündür.");
    }
}
