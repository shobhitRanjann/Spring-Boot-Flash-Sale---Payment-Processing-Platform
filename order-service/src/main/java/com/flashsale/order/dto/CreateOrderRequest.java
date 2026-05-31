package com.flashsale.order.dto;

import lombok.Data;

@Data
public class CreateOrderRequest {
    private Long userId;
    private Long productId;
    private Integer quantity;
}
