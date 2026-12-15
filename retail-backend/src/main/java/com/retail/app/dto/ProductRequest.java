package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ProductRequest {
    private String name;
    private String barcode;
    private BigDecimal purchasePrice; // Alış qiyməti (Maya)
    private BigDecimal salePrice;     // Satış qiyməti
    private Integer stockQuantity;    // Stok sayı
}