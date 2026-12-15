package com.retail.app.model.enums;

public enum TransferStatus {
    PENDING,  // Yolda (Göndərən təsdiqləyib, alan hələ yox)
    APPROVED, // Qəbul edildi (Stok oturdu)
    REJECTED  // İmtina edildi (Mal geri qayıtdı)
}
