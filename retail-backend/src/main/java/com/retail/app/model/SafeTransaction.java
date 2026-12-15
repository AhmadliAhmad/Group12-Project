package com.retail.app.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.retail.app.model.enums.SafeTransactionType;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Admin kassası (seyf) əməliyyatı. Hər filialın ayrıca Admin kassası var.
 * Filial kassası (cash_transactions) ilə qarışmasın deyə ayrıca cədvəldə saxlanılır.
 */
@Entity
@Table(name = "safe_transactions")
@Data
public class SafeTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private BigDecimal amount; // + kassaya gələn, - kassadan çıxan

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SafeTransactionType type;

    private String description;

    @ManyToOne
    @JoinColumn(name = "store_id", nullable = false)
    private Store store; // Hansı filialın Admin kassası

    @ManyToOne
    @JoinColumn(name = "company_id")
    private Company company; // Şirkətə ödənişdirsə

    @ManyToOne
    @JoinColumn(name = "user_id")
    @JsonIgnore // Şifrə və digər məlumatlar cavaba düşməsin
    private User user;

    @CreationTimestamp
    @Column(name = "transaction_date", nullable = false, updatable = false)
    private LocalDateTime date;

    /** Əməliyyatı edən işçinin adı (JSON-da "userFullName"). */
    public String getUserFullName() {
        return user != null ? user.getFullName() : null;
    }
}
