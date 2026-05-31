package com.flashsale.payment.dto;

import lombok.Data;

@Data
public class CreatePaymentRequest {
    private String orderId;
    private Long amount;
    private String paymentMethod;
    private String forceStatus;
}
