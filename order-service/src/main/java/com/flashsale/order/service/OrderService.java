package com.flashsale.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashsale.order.client.ProductClient;
import com.flashsale.order.dto.CreateOrderRequest;
import com.flashsale.order.dto.OrderResponse;
import com.flashsale.order.dto.ProductDto;
import com.flashsale.order.entity.Order;
import com.flashsale.order.enums.OrderStatus;
import com.flashsale.order.exception.DuplicateOrderException;
import com.flashsale.order.exception.IdempotencyConflictException;
import com.flashsale.order.exception.OrderNotFoundException;
import com.flashsale.order.repository.OrderRepository;
import com.flashsale.order.util.HashUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductClient productClient;
    private final ObjectMapper objectMapper;

    @Value("${order.expiry-minutes:2}")
    private int expiryMinutes;

    @Transactional
    public OrderResponse createOrder(String idempotencyKey, CreateOrderRequest request) {
        String payloadHash = hash(request);

        Order existing = orderRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            if (!existing.getIdempotencyPayloadHash().equals(payloadHash)) {
                throw new IdempotencyConflictException("Idempotency key reused with different payload");
            }
            return toResponse(existing);
        }

        if (orderRepository.existsByUserIdAndProductId(request.getUserId(), request.getProductId())) {
            throw new DuplicateOrderException("User already ordered this product");
        }

        ProductDto product = productClient.getProduct(request.getProductId());
        long totalAmount = product.getPrice() * request.getQuantity();

        productClient.reserveInventory(request.getProductId(), request.getQuantity());

        Order order = Order.builder()
            .userId(request.getUserId())
            .productId(request.getProductId())
            .quantity(request.getQuantity())
            .totalAmount(totalAmount)
            .status(OrderStatus.PAYMENT_PENDING)
            .idempotencyKey(idempotencyKey)
            .idempotencyPayloadHash(payloadHash)
            .expiresAt(LocalDateTime.now().plusMinutes(expiryMinutes))
            .build();

        Order saved = orderRepository.save(order);
        saved.setOrderId("ORD-" + saved.getId());
        return toResponse(orderRepository.save(saved));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String orderId) {
        return toResponse(findOrThrow(orderId));
    }

    @Transactional
    public void handlePaymentSuccess(String orderId) {
        Order order = orderRepository.findByOrderIdWithLock(orderId).orElse(null);
        if (order == null) return;

        if (order.getStatus() == OrderStatus.CONFIRMED) {
            log.info("Skipping duplicate payment success for already confirmed order: {}", orderId);
            return;
        }
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
            log.info("Ignoring payment success for order {} in status {}", orderId, order.getStatus());
            return;
        }

        order.setStatus(OrderStatus.CONFIRMED);
        orderRepository.save(order);
        productClient.confirmInventory(order.getProductId(), order.getQuantity());
    }

    @Transactional
    public void handlePaymentFailed(String orderId) {
        Order order = orderRepository.findByOrderIdWithLock(orderId).orElse(null);
        if (order == null) return;

        if (order.getStatus() == OrderStatus.PAYMENT_FAILED || order.getStatus() == OrderStatus.EXPIRED) {
            log.info("Skipping duplicate payment failure handling for order {} in status {}", orderId, order.getStatus());
            return;
        }
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
            log.info("Ignoring payment failure for order {} in status {}", orderId, order.getStatus());
            return;
        }

        order.setStatus(OrderStatus.PAYMENT_FAILED);
        orderRepository.save(order);
        productClient.releaseInventory(order.getProductId(), order.getQuantity());
    }

    @Transactional
    public void expireOrder(String orderId) {
        Order order = orderRepository.findByOrderIdWithLock(orderId).orElse(null);
        if (order == null) return;

        if (order.getStatus() == OrderStatus.EXPIRED) {
            log.info("Skipping duplicate expiry for order: {}", orderId);
            return;
        }
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING) {
            log.info("Ignoring expiry for order {} in status {}", orderId, order.getStatus());
            return;
        }

        order.setStatus(OrderStatus.EXPIRED);
        orderRepository.save(order);
        productClient.releaseInventory(order.getProductId(), order.getQuantity());
    }

    public Order findOrThrow(String orderId) {
        return orderRepository.findByOrderId(orderId)
            .orElseThrow(() -> new OrderNotFoundException("Order not found: " + orderId));
    }

    public OrderResponse toResponse(Order order) {
        return OrderResponse.builder()
            .orderId(order.getOrderId())
            .userId(order.getUserId())
            .productId(order.getProductId())
            .quantity(order.getQuantity())
            .totalAmount(order.getTotalAmount())
            .status(order.getStatus())
            .expiresAt(order.getExpiresAt())
            .createdAt(order.getCreatedAt())
            .build();
    }

    private String hash(Object obj) {
        try {
            return HashUtil.sha256(objectMapper.writeValueAsString(obj));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Serialization failed", e);
        }
    }
}
