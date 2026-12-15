package com.retail.app.model.enums;

public enum TransactionType {
    // --- SATIŞ ---
    SALE_CASH,         // Nağd Satış (+ Cash)
    SALE_CREDIT,       // Nisyə Satış (0 Cash, hesabat üçün)

    // --- QAYTARMA (VOZVRAT) ---
    REFUND_CASH,       // Nağd Qaytarma (- Cash)
    REFUND_CREDIT,     // Nisyə Qaytarma (0 Cash)

    // --- BORC VƏ BEH ---
    DEBT_COLLECTION,   // Borc Ödənişi qəbulu (+ Cash)
    BEH_IN,            // Beh Alınması (+ Cash)

    // --- KASSA MƏDAXİL/MƏXARİC (Finance Page) ---
    INCOME,            // Mədaxil / Satışdankənar Gəlir (+ Cash)
    EXPENSE,           // Məxaric / Xərc (- Cash) - İşıq, Qaz, Maaş və s.

    // --- TƏCHİZATÇI ---
    SUPPLIER_PAYMENT,  // Firmaya Ödəniş (- Cash)

    // --- TRANSFER (Gələcək üçün) ---
    TRANSFER_OUT,      // Başqa filiala pul göndərmə (- Cash)
    TRANSFER_IN        // Başqa filialdan pul gəlməsi (+ Cash)
}