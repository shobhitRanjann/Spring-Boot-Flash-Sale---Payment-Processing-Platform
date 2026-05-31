package com.flashsale.payment.dto;

import lombok.Data;

@Data
public class OrderDto {
    private String orderId;
    private Long userId;
    private Long productId;
    private Integer quantity;
    private Long totalAmount;
    private String status;
}
