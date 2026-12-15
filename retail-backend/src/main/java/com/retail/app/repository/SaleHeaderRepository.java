package com.retail.app.repository;

import com.retail.app.model.SaleHeader;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SaleHeaderRepository extends JpaRepository<SaleHeader, Long> {

    // --- MÖVCUD METODLAR ---
    List<SaleHeader> findAllByStoreId(Long storeId);
    Optional<SaleHeader> findByReceiptCodeAndStoreId(String code, Long storeId);
    Optional<SaleHeader> findByReceiptCodeIgnoreCase(String receiptCode);
    List<SaleHeader> findAllByCustomer_Id(Long customerId);

    // ==========================================
    // 1. ÜMUMİ HESABAT SORĞULARI (MAĞAZA ÜZRƏ)
    // ==========================================

    // A. KASSA GƏLİRİ (Faktiki ödəniş - Kassa qalığı üçün)
    @Query("SELECT COALESCE(SUM(s.paidAmount), 0) FROM SaleHeader s WHERE s.date BETWEEN :startDate AND :endDate AND s.store.id = :storeId")
    BigDecimal sumCashSalesByDate(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("storeId") Long storeId);

    // B. ÜMUMİ DÖVRİYYƏ (Çeklərin tam dəyəri - Satış Həcmi üçün)
    @Query("SELECT COALESCE(SUM(s.totalAmount), 0) FROM SaleHeader s WHERE s.date BETWEEN :startDate AND :endDate AND s.store.id = :storeId")
    BigDecimal sumTotalSalesByDate(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("storeId") Long storeId);

    // C. MAYA DƏYƏRİ (Mağaza üzrə) - Ümumi Xeyir üçün
    // ✅ DÜZƏLİŞ: Product cədvəli ilə JOIN edildi
    @Query("SELECT COALESCE(SUM(i.quantity * p.purchasePrice), 0) " +
            "FROM SaleHeader s " +
            "JOIN s.details i " +
            "JOIN i.product p " +
            "WHERE s.date BETWEEN :startDate AND :endDate AND s.store.id = :storeId")
    BigDecimal sumCostOfGoodsByDate(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("storeId") Long storeId);


    // ==========================================
    // 2. FƏRDİ SATICI ANALİZİ SORĞULARI (USER ÜZRƏ)
    // ==========================================

    // D. İŞÇİNİN SATIŞI (Dövriyyə)
    @Query("SELECT COALESCE(SUM(s.totalAmount), 0) FROM SaleHeader s WHERE s.date BETWEEN :startDate AND :endDate AND s.user.id = :userId")
    BigDecimal sumTotalSalesByUser(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("userId") Long userId);

    // E. İŞÇİNİN MAYA DƏYƏRİ (Cost)
    // ✅ DÜZƏLİŞ: Product cədvəli ilə JOIN edildi
    @Query("SELECT COALESCE(SUM(i.quantity * p.purchasePrice), 0) " +
            "FROM SaleHeader s " +
            "JOIN s.details i " +
            "JOIN i.product p " +
            "WHERE s.date BETWEEN :startDate AND :endDate AND s.user.id = :userId")
    BigDecimal sumCostByUser(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("userId") Long userId);

    // ✅ F. YENİ: İŞÇİNİN VOZVRAT ETDİYİ MALLARIN "İTİRİLMİŞ XEYRİ"
    // Statusu 'RETURNED' olan malların (Satış Qiyməti - Maya Dəyəri) fərqini toplayır.
    // ✅ DÜZƏLİŞ: Product JOIN edildi və COALESCE əlavə olundu ki, qiymət boş olsa xəta verməsin.
    @Query("SELECT COALESCE(SUM((i.sellPrice - COALESCE(p.purchasePrice, 0)) * i.quantity), 0) " +
            "FROM SaleHeader s " +
            "JOIN s.details i " +
            "JOIN i.product p " +
            "WHERE s.date BETWEEN :startDate AND :endDate " +
            "AND s.user.id = :userId " +
            "AND s.status = 'RETURNED'")
    BigDecimal sumRefundProfitByUser(@Param("startDate") LocalDateTime startDate,
                                     @Param("endDate") LocalDateTime endDate,
                                     @Param("userId") Long userId);
}