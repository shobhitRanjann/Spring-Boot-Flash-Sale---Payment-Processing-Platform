package com.flashsale.order.dto;

import com.flashsale.order.enums.OrderStatus;
import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;

@Data @Builder
public class OrderResponse {
    private String orderId;
    private Long userId;
    private Long productId;
    private Integer quantity;
    private Long totalAmount;
    private OrderStatus status;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
