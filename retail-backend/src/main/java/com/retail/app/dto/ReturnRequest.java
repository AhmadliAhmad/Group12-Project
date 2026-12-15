package com.retail.app.dto;

import com.retail.app.model.enums.PaymentType;
import lombok.Data;
import java.util.List;

@Data
public class ReturnRequest {
    private String originalReceiptCode; // Orijinal çek kodu (Məlumat üçün)
    private PaymentType paymentType;    // Pulu necə qaytarırıq? (Nağd / Nisyə)
    private List<ReturnItemRequest> items;
}