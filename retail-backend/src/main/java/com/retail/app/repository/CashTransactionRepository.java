package com.retail.app.repository;

import com.retail.app.model.CashTransaction;
import com.retail.app.model.enums.ExpenseCategory;
import com.retail.app.model.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CashTransactionRepository extends JpaRepository<CashTransaction, Long> {

    // --- MÖVCUD METODLAR ---

    // 1. Yalnız konkret mağazanın əməliyyatlarını gətir (Tarixə görə azalan)
    List<CashTransaction> findAllByStoreIdOrderByDateDesc(Long storeId);

    // 2. Yalnız konkret mağazanın balansını hesabla (Cəm)
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM CashTransaction t WHERE t.store.id = :storeId")
    BigDecimal calculateTotalBalanceByStore(@Param("storeId") Long storeId);

    // 3. Mağazaya görə sadə siyahı
    List<CashTransaction> findAllByStoreId(Long storeId);

    // 4. Təsvirə (Description) görə axtarış
    List<CashTransaction> findAllByDescriptionContaining(String description);

    // 5. Mağazalar arası ödənişləri hesabla (Transfer borcları üçün)
    @Query("SELECT COALESCE(SUM(ABS(c.amount)), 0) FROM CashTransaction c " +
            "WHERE c.store.id = :payerStoreId AND c.description LIKE CONCAT('%Mağaza ödənişi -> ', :receiverStoreName, '%')")
    BigDecimal calculateTotalPaymentsToStore(@Param("payerStoreId") Long payerStoreId, @Param("receiverStoreName") String receiverStoreName);

    // 6. Müştəri və ya Şirkət ödənişlərini tapmaq üçün
    List<CashTransaction> findAllByRelatedEntityId(Long relatedEntityId);


    // --- HESABAT SORĞULARI (REPORT) ---

    // A. Tarix aralığına və Tipə görə cəm (Ümumi Giriş/Çıxış üçün)
    @Query("SELECT COALESCE(SUM(c.amount), 0) FROM CashTransaction c WHERE c.type = :type AND c.date BETWEEN :startDate AND :endDate AND c.store.id = :storeId")
    BigDecimal sumAmountByTypeAndDate(@Param("type") TransactionType type, @Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("storeId") Long storeId);

    // B. Tarix aralığına və Kateqoriyaya görə cəm (Xərc növləri üçün - Sabit, Dəyişkən, Şirkət Ödənişi)
    @Query("SELECT COALESCE(SUM(ABS(c.amount)), 0) FROM CashTransaction c WHERE c.type = 'EXPENSE' AND c.expenseCategory = :category AND c.date BETWEEN :startDate AND :endDate AND c.store.id = :storeId")
    BigDecimal sumExpenseByCategoryAndDate(@Param("category") ExpenseCategory category, @Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("storeId") Long storeId);

    // ✅ YENİ: VOZVRAT (REFUND) ÜÇÜN XÜSUSİ GÜCLƏNDİRİLMİŞ METOD
    // Bu metod həm 'REFUND' kateqoriyasını, həm də adı 'Qaytarma' ilə başlayanları tapır.
    @Query("SELECT COALESCE(SUM(ABS(c.amount)), 0) FROM CashTransaction c " +
            "WHERE (c.expenseCategory = 'REFUND' OR c.description LIKE 'Qaytarma%') " +
            "AND c.date BETWEEN :startDate AND :endDate AND c.store.id = :storeId")
    BigDecimal sumRefundsByDate(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("storeId") Long storeId);

    // C. Borc ödənişlərini tapmaq (Income + RelatedEntityId doludur = Müştəri ödənişi)
    @Query("SELECT COALESCE(SUM(c.amount), 0) FROM CashTransaction c WHERE c.type = 'INCOME' AND c.relatedEntityId IS NOT NULL AND c.date BETWEEN :startDate AND :endDate AND c.store.id = :storeId")
    BigDecimal sumDebtPaymentsByDate(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("storeId") Long storeId);


    // ==========================================
    // SATICI PERFORMANSI ÜÇÜN
    // ==========================================

    // D. Konkret işçinin (User) kassadan etdiyi xərclər (Maaş, avans, yemək və s.)
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM CashTransaction t " +
            "WHERE t.date BETWEEN :startDate AND :endDate AND t.user.id = :userId AND t.type = 'EXPENSE'")
    BigDecimal sumExpenseByUser(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate, @Param("userId") Long userId);
}