package com.retail.app.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;

@Entity
@Table(name = "transfer_details")
@Data
public class TransferDetail {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "transfer_header_id")
    @JsonIgnore // Sonsuz dövrün qarşısını alır (Header -> Detail -> Header...)
    private TransferHeader transferHeader;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product; // Göndərən mağazadakı məhsul ID-si

    private Integer quantity;
    private BigDecimal price; // O anki maya dəyəri
}