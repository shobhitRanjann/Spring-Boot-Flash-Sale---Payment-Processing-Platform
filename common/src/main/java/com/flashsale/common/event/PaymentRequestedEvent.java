package com.flashsale.common.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRequestedEvent {
    private String paymentId;
    private String orderId;
    private Long amount;
    private String paymentMethod;
    private String forceStatus;
}
