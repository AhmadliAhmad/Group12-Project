package com.retail.app.model;

import com.retail.app.model.enums.ExpenseCategory;
import com.retail.app.model.enums.TransactionType;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "cash_transactions")
@Data
public class CashTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private BigDecimal amount; // Məbləğ

    @Enumerated(EnumType.STRING)
    private TransactionType type; // INCOME (Mədaxil) və ya EXPENSE (Məxaric)

    private String description; // Təsvir

    private Long relatedEntityId; // Satış ID və ya Müştəri ID (əgər varsa)

    // ✅ DÜZƏLİŞ: Sahənin adını 'date' etdik ki, Service-də p.getDate() işləsin.
    // Verilənlər bazasında sütun adı 'transaction_date' kimi qalır.
    @CreationTimestamp
    @Column(name = "transaction_date", nullable = false, updatable = false)
    private LocalDateTime date;

    @ManyToOne
    @JoinColumn(name = "store_id")
    private Store store; // Hansı mağazanın kassasından gedir?

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user; // Əməliyyatı edən işçi

    @Enumerated(EnumType.STRING)
    private ExpenseCategory expenseCategory; // Xərc kateqoriyası (Sabit/Dəyişkən)
}