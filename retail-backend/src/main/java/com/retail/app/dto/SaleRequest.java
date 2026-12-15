package com.retail.app.dto;

import com.retail.app.model.enums.PaymentType;
import com.retail.app.model.enums.SaleStatus;
import jakarta.validation.constraints.Min;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class SaleRequest {
    private Long customerId;
    private SaleStatus status;           // COMPLETED, RESERVED
    private PaymentType paymentType;

    @Min(value = 0, message = "Ödəniş mənfi ola bilməz")
    private BigDecimal paidAmount;// CASH, CREDIT
    // ✅ YENİ ƏLAVƏ: Satış haqqında qeyd
    private String description;

    private List<SaleItemRequest> items; // Satılan mallar
}