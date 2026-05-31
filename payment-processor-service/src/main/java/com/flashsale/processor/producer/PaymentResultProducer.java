package com.flashsale.processor.producer;

import com.flashsale.common.event.PaymentResultEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentResultProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topics.payment-success}")
    private String paymentSuccessTopic;

    @Value("${kafka.topics.payment-failed}")
    private String paymentFailedTopic;

    public void publishSuccess(PaymentResultEvent event) {
        kafkaTemplate.send(paymentSuccessTopic, event.getPaymentId(), event);
    }

    public void publishFailed(PaymentResultEvent event) {
        kafkaTemplate.send(paymentFailedTopic, event.getPaymentId(), event);
    }
}
