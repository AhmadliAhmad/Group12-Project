package com.retail.app.dto;

import com.retail.app.model.enums.PaymentType;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class PurchaseHeaderDTO {
    private Long id;
    private String invoiceNumber; // receiptCode
    private String supplierName;
    private String userName; // İcraçı
    private String storeName;
    private LocalDateTime purchaseDate;
    private BigDecimal totalAmount;
    private PaymentType paymentType;

    // Əsas hissə: Detallar siyahısı DTO formatında
    private List<PurchaseDetailDTO> details;
}