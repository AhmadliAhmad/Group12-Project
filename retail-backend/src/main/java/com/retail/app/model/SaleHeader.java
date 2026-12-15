package com.retail.app.model;

import com.retail.app.model.enums.PaymentType;
import com.retail.app.model.enums.SaleStatus;
import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "sale_headers")
@Data
public class SaleHeader {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String receiptCode;

    @ManyToOne
    @JoinColumn(name = "customer_id")
    private Customer customer;

    // Satışı edən işçi (User)
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    private LocalDateTime date;

    // Total price of all items (e.g., 1000 AZN)
    private BigDecimal totalAmount;

    // How much they have paid so far (e.g., 100 AZN Beh)
    @Column(name = "paid_amount")
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    private SaleStatus status;

    @Enumerated(EnumType.STRING)
    private PaymentType paymentType;

    // ✅ YENİ ƏLAVƏ: Qeyd hissəsi (Description)
    // columnDefinition = "TEXT" uzun mətnlər yazmağa imkan verir
    @Column(columnDefinition = "TEXT")
    private String description;

    // fetch = FetchType.EAGER: Tarixçəyə girəndə malların siyahısını dərhal gətirir
    @OneToMany(mappedBy = "saleHeader", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<SaleDetail> details = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "store_id")
    private Store store; // Satış hansı filialda olub?

    @PrePersist
    protected void onCreate() {
        this.date = LocalDateTime.now();
        if (this.receiptCode == null) {
            this.receiptCode = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
        // Safety check to ensure paidAmount is never null
        if (this.paidAmount == null) {
            this.paidAmount = BigDecimal.ZERO;
        }
    }
}