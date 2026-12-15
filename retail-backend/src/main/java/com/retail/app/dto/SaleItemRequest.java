package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class SaleItemRequest {
    private Long productId;
    private Integer quantity;
    private BigDecimal manualPrice; // Satıcının yazdığı qiymət
}