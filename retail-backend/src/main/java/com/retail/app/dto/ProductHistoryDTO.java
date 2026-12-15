package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ProductHistoryDTO {
    private Long id;            // Əməliyyat ID
    private LocalDateTime date; // Tarix
    private String type;        // "SALE" və ya "PURCHASE"
    private Integer quantity;   // Say
    private BigDecimal price;   // Qiymət
    private String relatedParty; // Müştəri və ya Şirkət adı
    private String operator;
}