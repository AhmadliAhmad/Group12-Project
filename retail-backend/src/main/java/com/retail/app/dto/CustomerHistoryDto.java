package com.retail.app.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class CustomerHistoryDto {
    private Long id;
    private LocalDateTime date;
    private String code;        // Çek kodu və ya Ödəniş ID
    private String type;        // "SATIŞ" və ya "ÖDƏNİŞ"
    private BigDecimal totalAmount; // Satış məbləği (Borc artırır)
    private BigDecimal paidAmount;  // Ödənilən (Borc azaldır)
    private String executor;    // İcraçı (Satıcı/Kassir)
}