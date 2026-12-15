package com.retail.app.mapper;

import com.retail.app.dto.PurchaseDetailDTO;
import com.retail.app.dto.PurchaseHeaderDTO;
import com.retail.app.model.PurchaseDetail;
import com.retail.app.model.PurchaseHeader;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.stream.Collectors;

@Component
public class PurchaseMapper {

    // --- Header DTO ---
    public PurchaseHeaderDTO toHeaderDTO(PurchaseHeader entity) {
        if (entity == null) return null;

        PurchaseHeaderDTO dto = new PurchaseHeaderDTO();
        dto.setId(entity.getId());
        dto.setInvoiceNumber(entity.getReceiptCode());
        dto.setPurchaseDate(entity.getPurchaseDate());
        dto.setTotalAmount(entity.getTotalAmount());
        dto.setPaymentType(entity.getPaymentType());

        // 1. Şirkət Adı (Null Check ilə)
        if (entity.getSupplierCompany() != null) {
            dto.setSupplierName(entity.getSupplierCompany().getName());
        } else {
            dto.setSupplierName("Naməlum Şirkət");
        }

        // 2. İcraçı Adı
        if (entity.getUser() != null) {
            dto.setUserName(entity.getUser().getFullName());
        }

        // 3. Detallar
        if (entity.getDetails() != null) {
            dto.setDetails(entity.getDetails().stream()
                    .map(this::toDetailDTO)
                    .collect(Collectors.toList()));
        } else {
            dto.setDetails(Collections.emptyList());
        }

        return dto;
    }

    // --- Detail DTO ---
    public PurchaseDetailDTO toDetailDTO(PurchaseDetail entity) {
        if (entity == null) return null;

        PurchaseDetailDTO dto = new PurchaseDetailDTO();
        dto.setId(entity.getId());
        dto.setQuantity(entity.getQuantity());
        dto.setPurchasePrice(entity.getPurchasePrice());

        // 4. Məhsul Adı və Barkod (Düzgün Mapping)
        if (entity.getProduct() != null) {
            dto.setProductName(entity.getProduct().getName());
            dto.setBarcode(entity.getProduct().getBarcode());
        } else {
            dto.setProductName("Silinib");
            dto.setBarcode("-");
        }

        // Sətir cəmi
        BigDecimal price = entity.getPurchasePrice() != null ? entity.getPurchasePrice() : BigDecimal.ZERO;
        BigDecimal qty = new BigDecimal(entity.getQuantity());
        dto.setLineTotal(price.multiply(qty));

        return dto;
    }
}