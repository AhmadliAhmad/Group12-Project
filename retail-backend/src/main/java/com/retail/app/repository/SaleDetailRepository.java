package com.retail.app.repository;

import com.retail.app.model.SaleDetail;
import com.retail.app.model.enums.SaleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SaleDetailRepository extends JpaRepository<SaleDetail, Long> {

    // Məhsul ID-sinə görə satış detallarını gətir
    List<SaleDetail> findAllByProductId(Long productId);

    // AI sifariş tövsiyəsi üçün: filialda verilmiş tarixdən bəri hər məhsul üzrə xalis satılan say.
    // Qaytarma çekləri (R-...) çıxılır; ləğv edilmiş satışlar (RETURNED, R- olmayan) sayılmır.
    // Nəticə: [productId, xalis say]
    @Query("SELECT d.product.id, SUM(CASE WHEN h.status = :returned THEN -d.quantity ELSE d.quantity END) " +
            "FROM SaleDetail d JOIN d.saleHeader h " +
            "WHERE h.store.id = :storeId AND h.date >= :since " +
            "AND (h.status <> :returned OR h.receiptCode LIKE 'R-%') " +
            "GROUP BY d.product.id")
    List<Object[]> sumNetSoldByProductSince(@Param("storeId") Long storeId,
                                            @Param("since") LocalDateTime since,
                                            @Param("returned") SaleStatus returned);
}
