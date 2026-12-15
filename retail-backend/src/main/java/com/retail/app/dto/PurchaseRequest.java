package com.retail.app.dto;

import com.retail.app.model.enums.PaymentType;
import lombok.Data;
import java.util.List;

@Data // <--- BU DA VACİBDİR
public class PurchaseRequest {
    private Long companyId;       // Hansı şirkətdən alırıq?
    private PaymentType paymentType; // CASH (Nağd) və ya CREDIT (Nisyə)
    private List<PurchaseItemRequest> items; // Malların siyahısı
    // ✅ YENİ: Müdrün seçdiyi satıcının ID-si (Könüllü)
    private Long sellerId;
}