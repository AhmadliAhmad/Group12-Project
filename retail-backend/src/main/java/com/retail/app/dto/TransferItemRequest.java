package com.retail.app.dto;

import lombok.Data;

@Data
public class TransferItemRequest {
    private Long productId;
    private Integer quantity;
}