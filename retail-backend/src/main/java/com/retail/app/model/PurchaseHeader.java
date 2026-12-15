package com.retail.app.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.retail.app.model.enums.PaymentType;
import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Entity
@Table(name = "purchase_headers")
@Data
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class PurchaseHeader {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String receiptCode; // Qaimə nömrəsi

    @Enumerated(EnumType.STRING)
    private PaymentType paymentType;

    private BigDecimal totalAmount;

    private LocalDateTime purchaseDate;

    @PrePersist
    protected void onCreate() {
        this.purchaseDate = LocalDateTime.now();
        if (this.receiptCode == null) {
            this.receiptCode = "P-" + UUID.randomUUID().toString()
                    .substring(0, 6).toUpperCase();
        }
    }

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "company_id")
    private Company supplierCompany;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id")
    @JsonIgnore
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "store_id")
    @JsonIgnore
    private Store store;

    @OneToMany(mappedBy = "purchaseHeader", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<PurchaseDetail> details;
}
