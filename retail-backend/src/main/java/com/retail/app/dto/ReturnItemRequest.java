package com.retail.app.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ReturnItemRequest {
    private Long productId;
    private Integer quantity; // Qaytarılan say
    private BigDecimal price; // Hansı qiymətə satılmışdı?
}