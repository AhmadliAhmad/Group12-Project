package com.retail.app.model;

import com.retail.app.model.enums.TransferStatus;
import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "transfer_headers")
@Data
public class TransferHeader {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "from_store_id")
    private Store fromStore; // Göndərən

    @ManyToOne
    @JoinColumn(name = "to_store_id")
    private Store toStore;   // Qəbul edən

    private LocalDateTime date;

    private BigDecimal totalAmount; // Transferin ümumi dəyəri (Maya dəyəri ilə)

    @Enumerated(EnumType.STRING)
    private TransferStatus status; // PENDING, APPROVED, REJECTED

    @OneToMany(mappedBy = "transferHeader", cascade = CascadeType.ALL)
    private List<TransferDetail> details;

    @PrePersist
    protected void onCreate() {
        this.date = LocalDateTime.now();
        if (this.status == null) this.status = TransferStatus.PENDING;
    }
}