package com.retail.app.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.Where;
import java.math.BigDecimal;

@Entity
@Table(name = "customers")
@Data
@NoArgsConstructor
@AllArgsConstructor
// 1. This overrides the default DELETE command
@SQLDelete(sql = "UPDATE customers SET deleted = true WHERE id = ?")
// 2. This automatically filters out deleted rows in ALL queries (findAll, findById, etc.)
@Where(clause = "deleted = false")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "phone_number", unique = true)
    private String phoneNumber;

    @Column(name = "current_debt", nullable = false)
    private BigDecimal currentDebt = BigDecimal.ZERO;

    @ManyToOne
    @JoinColumn(name = "store_id")
    private Store store;

    // 3. The Flag (Default is false, meaning "Active")
    @Column(name = "deleted")
    private boolean deleted = false;

}