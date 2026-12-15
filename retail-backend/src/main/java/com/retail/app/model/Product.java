package com.retail.app.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
@Data // <--- Getter/Setter metodlarını (setPurchasePrice və s.) bu yaradır
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name; // Məhsulun adı

    @Column(nullable = true)
    private String barcode; // Barkod

    private Integer stockQuantity; // Anbardakı say

    private Integer reservedQuantity = 0; // Rezerv olunmuş say (Beh)

    private Integer minStockAlert; // Kritik say xəbərdarlığı

    // --- YENİ DÜZƏLİŞ EDİLƏN SAHƏLƏR ---

    private BigDecimal purchasePrice; // Son Alış Qiyməti (Maya dəyəri)

    private BigDecimal salePrice;     // Satış Qiyməti

    // ------------------------------------

    @ManyToOne
    @JoinColumn(name = "store_id")
    private Store store; // Hansı mağazaya aiddir?

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    // Uyğunluq üçün köhnə sahə adını dəstəkləmək istəsəniz,
    // aşağıdakı metodu əlavə edə bilərsiniz (amma yuxarıdakı field daha yaxşıdır):
    public BigDecimal getLastBuyPrice() {
        return this.purchasePrice;
    }

    public void setLastBuyPrice(BigDecimal price) {
        this.purchasePrice = price;
    }
}