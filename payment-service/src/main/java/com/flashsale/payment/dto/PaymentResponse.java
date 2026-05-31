package com.flashsale.payment.dto;

import com.flashsale.payment.enums.PaymentStatus;
import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;

@Data @Builder
public class PaymentResponse {
    private String paymentId;
    private String orderId;
    private Long amount;
    private String paymentMethod;
    private PaymentStatus status;
    private LocalDateTime createdAt;
}
