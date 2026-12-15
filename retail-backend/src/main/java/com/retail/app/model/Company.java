package com.retail.app.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;

@Entity
@Table(name = "companies")
@Data // Getter və Setter-ləri avtomatik yaradır
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name; // Şirkət adı

    private String phone; // Telefon

    // --- YENİ ƏLAVƏ EDİLƏN HİSSƏ ---
    // Bu sahə əlavə olunduqdan sonra xəta düzələcək
    private String description; // Qeyd (Təsvir)
    // -------------------------------

    private BigDecimal currentDebt = BigDecimal.ZERO; // Bizim şirkətə olan borcumuz (Default 0)

    @ManyToOne
    @JoinColumn(name = "store_id")
    private Store store; // Hansı mağazanın təchizatçısıdır?

    // Null check üçün (Sığorta - NullPointerException qarşısını alır)
    public BigDecimal getCurrentDebt() {
        return currentDebt == null ? BigDecimal.ZERO : currentDebt;
    }
}