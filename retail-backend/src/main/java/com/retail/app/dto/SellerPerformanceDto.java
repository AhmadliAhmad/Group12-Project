package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class SellerPerformanceDto {
    private String fullName;         // Satıcının adı
    private BigDecimal totalSales;   // Nə qədərlik satıb (Dövriyyə)
    private BigDecimal totalCost;    // Sattığı malın mayası
    private BigDecimal grossProfit;  // Satışdan qalan xeyir
    private BigDecimal personalExpenses; // Özünə götürdüyü xərclər (Yemək, avans və s.)
    private BigDecimal netProfit;    // Cibə qalan xalis xeyir
    private BigDecimal refundedProfit;
}