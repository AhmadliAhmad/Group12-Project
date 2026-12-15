package com.retail.app.repository;

import com.retail.app.model.TransferHeader;
import com.retail.app.model.enums.TransferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface TransferHeaderRepository extends JpaRepository<TransferHeader, Long> {
    // Müəyyən bir mağazaya gələn və hələ "PENDING" (Gözləmədə) olan transferləri tapmaq üçün
    List<TransferHeader> findAllByToStoreIdAndStatus(Long toStoreId, TransferStatus status);

    @Query("SELECT COALESCE(SUM(t.totalAmount), 0) FROM TransferHeader t " +
            "WHERE t.fromStore.id = :fromId AND t.toStore.id = :toId AND t.status = 'APPROVED'")
    BigDecimal calculateTotalTransfers(@Param("fromId") Long fromStoreId, @Param("toId") Long toStoreId);
}