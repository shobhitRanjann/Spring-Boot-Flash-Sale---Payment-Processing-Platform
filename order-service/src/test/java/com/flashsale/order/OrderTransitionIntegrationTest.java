package com.flashsale.order;

import com.flashsale.order.client.ProductClient;
import com.flashsale.order.entity.Order;
import com.flashsale.order.enums.OrderStatus;
import com.flashsale.order.repository.OrderRepository;
import com.flashsale.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class OrderTransitionIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @MockBean
    private ProductClient productClient;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        reset(productClient);
    }

    @Test
    void duplicatePaymentSuccess_isIdempotent_andConfirmsInventoryOnce() {
        Order order = orderRepository.save(Order.builder()
            .orderId("ORD-200")
            .userId(1L)
            .productId(10L)
            .quantity(2)
            .totalAmount(200000L)
            .status(OrderStatus.PAYMENT_PENDING)
            .idempotencyKey("IDEMP-200")
            .idempotencyPayloadHash("hash")
            .expiresAt(LocalDateTime.now().plusMinutes(2))
            .build());

        orderService.handlePaymentSuccess(order.getOrderId());
        orderService.handlePaymentSuccess(order.getOrderId());

        Order reloaded = orderRepository.findByOrderId(order.getOrderId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        verify(productClient, times(1)).confirmInventory(10L, 2);
        verify(productClient, never()).releaseInventory(anyLong(), anyInt());
    }

    @Test
    void paymentSuccess_andExpiryRace_allowsSingleTerminalTransition() throws Exception {
        Order order = orderRepository.save(Order.builder()
            .orderId("ORD-201")
            .userId(1L)
            .productId(11L)
            .quantity(1)
            .totalAmount(100000L)
            .status(OrderStatus.PAYMENT_PENDING)
            .idempotencyKey("IDEMP-201")
            .idempotencyPayloadHash("hash")
            .expiresAt(LocalDateTime.now().minusMinutes(1))
            .build());

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            executor.submit(() -> {
                ready.countDown();
                await(start);
                orderService.handlePaymentSuccess(order.getOrderId());
            });

            executor.submit(() -> {
                ready.countDown();
                await(start);
                orderService.expireOrder(order.getOrderId());
            });

            assertThat(ready.await(2, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            executor.shutdown();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }

        Order reloaded = orderRepository.findByOrderId(order.getOrderId()).orElseThrow();
        assertThat(reloaded.getStatus()).isIn(OrderStatus.CONFIRMED, OrderStatus.EXPIRED);

        if (reloaded.getStatus() == OrderStatus.CONFIRMED) {
            verify(productClient, times(1)).confirmInventory(11L, 1);
            verify(productClient, never()).releaseInventory(11L, 1);
        } else {
            verify(productClient, times(1)).releaseInventory(11L, 1);
            verify(productClient, never()).confirmInventory(11L, 1);
        }
    }

    private void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(2, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
