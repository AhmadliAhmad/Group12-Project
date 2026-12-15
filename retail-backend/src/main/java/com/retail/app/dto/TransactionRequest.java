package com.retail.app.dto;

import com.retail.app.model.enums.ExpenseCategory;
import com.retail.app.model.enums.TransactionType;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class TransactionRequest {

    private BigDecimal amount;      // Məbləğ
    private String description;     // Təsvir (Məs: Çay pulu, Taksi)
    private TransactionType type;   // INCOME (Mədaxil) və ya EXPENSE (Məxaric)

    // --- YENİ ƏLAVƏ: MAĞAZA SEÇİMİ ---
    // Əgər Admin başqa filial üçün məxaric edirsə, bu sahə dolacaq.
    // Əgər boş gələrsə, sistem avtomatik işçinin öz mağazasını götürəcək.
    private Long storeId;

    // --- ƏLAVƏ SAHƏLƏR (Gələcək üçün) ---
    // Əgər bu bir müştəri borc ödənişidirsə:
    private Long relatedCustomerId;

    // Əgər bu bir firmaya ödənişdirsə:
    private Long relatedCompanyId;

    // ✅ YENİ: Seçilən satıcının ID-si (Müdür üçün)
    private Long sellerId;

    private ExpenseCategory expenseCategory;
}