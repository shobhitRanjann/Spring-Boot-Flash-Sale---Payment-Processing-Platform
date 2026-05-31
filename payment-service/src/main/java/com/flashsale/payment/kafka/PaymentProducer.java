package com.flashsale.payment.kafka;

import com.flashsale.common.event.PaymentRequestedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topics.payment-requested}")
    private String paymentRequestedTopic;

    public void publishPaymentRequested(PaymentRequestedEvent event) {
        kafkaTemplate.send(paymentRequestedTopic, event.getPaymentId(), event);
    }
}
