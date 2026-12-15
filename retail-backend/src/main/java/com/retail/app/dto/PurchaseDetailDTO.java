package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class PurchaseDetailDTO {
    private Long id;
    private String productName;
    private String barcode;
    private int quantity;
    private BigDecimal purchasePrice;
    private BigDecimal lineTotal; // Sətir cəmi (Say * Qiymət)
}