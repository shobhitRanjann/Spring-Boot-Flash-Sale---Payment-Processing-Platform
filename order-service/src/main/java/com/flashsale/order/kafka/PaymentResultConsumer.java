package com.flashsale.order.kafka;

import com.flashsale.common.event.PaymentResultEvent;
import com.flashsale.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentResultConsumer {

    private final OrderService orderService;

    @KafkaListener(topics = "${kafka.topics.payment-success}", groupId = "order-service-group")
    public void onPaymentSuccess(PaymentResultEvent event) {
        log.info("Payment success received for order: {}", event.getOrderId());
        orderService.handlePaymentSuccess(event.getOrderId());
    }

    @KafkaListener(topics = "${kafka.topics.payment-failed}", groupId = "order-service-group")
    public void onPaymentFailed(PaymentResultEvent event) {
        log.info("Payment failed received for order: {}", event.getOrderId());
        orderService.handlePaymentFailed(event.getOrderId());
    }
}
