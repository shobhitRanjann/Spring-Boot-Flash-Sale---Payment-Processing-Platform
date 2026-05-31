package com.flashsale.order.scheduler;

import com.flashsale.order.entity.Order;
import com.flashsale.order.enums.OrderStatus;
import com.flashsale.order.repository.OrderRepository;
import com.flashsale.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderExpiryScheduler {

    private final OrderRepository orderRepository;
    private final OrderService orderService;

    @Scheduled(fixedDelayString = "${scheduler.expiry-check-interval-ms:30000}")
    public void expireOrders() {
        List<Order> expired = orderRepository.findByStatusAndExpiresAtBefore(
            OrderStatus.PAYMENT_PENDING, LocalDateTime.now());
        for (Order order : expired) {
            log.info("Expiring order: {}", order.getOrderId());
            orderService.expireOrder(order.getOrderId());
        }
        if (!expired.isEmpty()) log.info("Expired {} orders", expired.size());
    }
}
