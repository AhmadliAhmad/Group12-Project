package com.retail.app.dto;

import lombok.Data;
import java.util.List;

@Data
public class TransferRequest {
    private Long toStoreId; // Hansı mağazaya gedir?
    private List<TransferItemRequest> items; // Hansı mallar?
}