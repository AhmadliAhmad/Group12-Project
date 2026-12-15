package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List; // ✅ BU IMPORT VACİBDİR

@Data
public class ReportDto {
    // --- 1. MƏDAXİL (KASSA GİRİŞİ) ---
    private BigDecimal totalIncome;          // Cəmi giriş
    private BigDecimal incomeFromSales;      // Satışdan gələn (Yalnız ödənilən hissə)
    private BigDecimal incomeFromDebt;       // Borc ödənişindən gələn

    // --- 2. MƏXARİC (KASSA ÇIXIŞI) ---
    private BigDecimal totalExpense;         // Cəmi çıxış
    private BigDecimal expenseFixed;         // Sabit (Maaş, Kirayə)
    private BigDecimal expenseVariable;      // Dəyişkən (Kommunal, Yemək)
    private BigDecimal expenseCompany;       // Nisyə (Köhnə)
    private BigDecimal expenseRefund;        // Vozvrat (Qaytarma)
    private BigDecimal expenseCompanyPayment; // Şirkətlərə edilən ödənişlər

    // --- 3. XALİS KASSA QALIĞI ---
    private BigDecimal netProfit;            // Faktiki kassa qalığı (Giriş - Çıxış)

    // ==========================================
    // ✅ 4. SATIŞ MƏNFƏƏTİ (XEYİR) ANALİZİ
    // ==========================================

    // Satışların tam dəyəri (Nisyə + Nəğd daxil). "Nə qədərlik mal satmışıq?"
    private BigDecimal totalSalesTurnover;

    // Satılan malların bizə gəliş qiyməti (Maya dəyəri)
    private BigDecimal totalCostOfGoods;

    // Xalis Xeyir (Dövriyyə - Maya Dəyəri)
    private BigDecimal grossProfit;

    // ==========================================
    // ✅ 5. SATICILARIN PERFORMANSI (YENİ)
    // ==========================================
    private List<SellerPerformanceDto> sellerPerformances;
}