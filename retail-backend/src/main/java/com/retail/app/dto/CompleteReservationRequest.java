package com.retail.app.dto;

import com.retail.app.model.enums.PaymentType;
import lombok.Data;

@Data
public class CompleteReservationRequest {
    private Long saleId;
    private PaymentType paymentType;
}