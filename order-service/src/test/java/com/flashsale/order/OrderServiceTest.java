package com.flashsale.order;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashsale.order.client.ProductClient;
import com.flashsale.order.dto.CreateOrderRequest;
import com.flashsale.order.dto.ProductDto;
import com.flashsale.order.entity.Order;
import com.flashsale.order.enums.OrderStatus;
import com.flashsale.order.exception.DuplicateOrderException;
import com.flashsale.order.exception.IdempotencyConflictException;
import com.flashsale.order.repository.OrderRepository;
import com.flashsale.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private ProductClient productClient;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private OrderService orderService;

    private CreateOrderRequest request;
    private ProductDto product;

    @BeforeEach
    void setUp() throws Exception {
        request = new CreateOrderRequest();
        request.setUserId(101L); request.setProductId(1L); request.setQuantity(2);

        product = new ProductDto();
        product.setId(1L); product.setPrice(100000L); product.setStock(10);
        product.setReservedStock(0);
        product.setSaleStartTime(LocalDateTime.now().minusHours(1));
        product.setSaleEndTime(LocalDateTime.now().plusHours(1));

        lenient().when(objectMapper.writeValueAsString(any())).thenReturn("{}");
    }

    @Test
    void createOrder_throwsIdempotencyConflict_whenPayloadDiffers() {
        Order existing = Order.builder()
            .orderId("ORD-1").idempotencyKey("KEY-1")
            .idempotencyPayloadHash("different-hash")
            .status(OrderStatus.PAYMENT_PENDING).build();
        when(orderRepository.findByIdempotencyKey("KEY-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> orderService.createOrder("KEY-1", request))
            .isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void createOrder_throwsDuplicateOrder_whenUserAlreadyOrdered() {
        when(orderRepository.findByIdempotencyKey("KEY-1")).thenReturn(Optional.empty());
        when(orderRepository.existsByUserIdAndProductId(101L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> orderService.createOrder("KEY-1", request))
            .isInstanceOf(DuplicateOrderException.class);
    }

    @Test
    void createOrder_reservesInventoryAndSaves_onHappyPath() {
        when(orderRepository.findByIdempotencyKey("KEY-1")).thenReturn(Optional.empty());
        when(orderRepository.existsByUserIdAndProductId(101L, 1L)).thenReturn(false);
        when(productClient.getProduct(1L)).thenReturn(product);
        Order saved = Order.builder().id(1L).orderId("ORD-1")
            .userId(101L).productId(1L).quantity(2).totalAmount(200000L)
            .status(OrderStatus.PAYMENT_PENDING)
            .idempotencyKey("KEY-1").idempotencyPayloadHash("hash")
            .createdAt(LocalDateTime.now()).expiresAt(LocalDateTime.now().plusMinutes(2))
            .build();
        when(orderRepository.save(any())).thenReturn(saved);

        var response = orderService.createOrder("KEY-1", request);
        assertThat(response.getTotalAmount()).isEqualTo(200000L);
        verify(productClient).reserveInventory(eq(1L), eq(2));
    }

    @Test
    void handlePaymentSuccess_confirmsInventory_onceFromPending() {
        Order pending = Order.builder()
            .orderId("ORD-1")
            .productId(1L)
            .quantity(2)
            .status(OrderStatus.PAYMENT_PENDING)
            .build();
        when(orderRepository.findByOrderIdWithLock("ORD-1")).thenReturn(Optional.of(pending));

        orderService.handlePaymentSuccess("ORD-1");

        assertThat(pending.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        verify(orderRepository).save(pending);
        verify(productClient).confirmInventory(1L, 2);
    }

    @Test
    void handlePaymentSuccess_skipsDuplicate_whenAlreadyConfirmed() {
        Order confirmed = Order.builder()
            .orderId("ORD-1")
            .productId(1L)
            .quantity(2)
            .status(OrderStatus.CONFIRMED)
            .build();
        when(orderRepository.findByOrderIdWithLock("ORD-1")).thenReturn(Optional.of(confirmed));

        orderService.handlePaymentSuccess("ORD-1");

        verify(orderRepository, never()).save(any());
        verify(productClient, never()).confirmInventory(anyLong(), anyInt());
    }

    @Test
    void handlePaymentFailed_skipsRelease_whenAlreadyExpired() {
        Order expired = Order.builder()
            .orderId("ORD-1")
            .productId(1L)
            .quantity(2)
            .status(OrderStatus.EXPIRED)
            .build();
        when(orderRepository.findByOrderIdWithLock("ORD-1")).thenReturn(Optional.of(expired));

        orderService.handlePaymentFailed("ORD-1");

        verify(orderRepository, never()).save(any());
        verify(productClient, never()).releaseInventory(anyLong(), anyInt());
    }
}
