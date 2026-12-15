package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data // <--- BU ANNOTASİYA MÜTLƏQ OLMALIDIR
public class PurchaseItemRequest {
    private Long productId;
    private Integer quantity;
    private BigDecimal purchasePrice; // Alış qiyməti
    private BigDecimal salePrice;     // Satış qiyməti (Optional - dəyişmək istəsə)
}