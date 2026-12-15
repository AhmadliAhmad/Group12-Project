package com.retail.app.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;

@Entity
@Table(name = "sale_details")
@Data
public class SaleDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // --- ƏLAQƏLƏR ---

    @ManyToOne
    @JoinColumn(name = "sale_header_id")
    @JsonIgnore // <--- BU ÇOX VACİBDİR: Sonsuz dövrün qarşısını alır (Header -> Detail -> Header...)
    private SaleHeader saleHeader;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product; // Satılan məhsulun məlumatları (Adı, barkodu və s. burdan oxunacaq)

    // --- MƏLUMATLAR ---

    private Integer quantity; // Satılan say

    @Column(name = "sell_price")
    private BigDecimal sellPrice; // Satış anındakı qiymət (Endirimli ola bilər)

    @Column(name = "original_buy_price")
    private BigDecimal originalBuyPrice; // Satış anındakı maya dəyəri (Mənfəət hesablamaq üçün)
}