package com.flashsale.payment.kafka;

import com.flashsale.common.event.PaymentResultEvent;
import com.flashsale.payment.entity.Payment;
import com.flashsale.payment.enums.PaymentStatus;
import com.flashsale.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentResultConsumer {

    private final PaymentRepository paymentRepository;

    @KafkaListener(topics = "${kafka.topics.payment-success}", groupId = "payment-service-group")
    @Transactional
    public void onSuccess(PaymentResultEvent event) {
        log.info("Payment success event received: {}", event.getPaymentId());
        updateStatus(event.getPaymentId(), PaymentStatus.SUCCESS);
    }

    @KafkaListener(topics = "${kafka.topics.payment-failed}", groupId = "payment-service-group")
    @Transactional
    public void onFailed(PaymentResultEvent event) {
        log.info("Payment failed event received: {}", event.getPaymentId());
        updateStatus(event.getPaymentId(), PaymentStatus.FAILED);
    }

    private void updateStatus(String paymentId, PaymentStatus status) {
        Payment payment = paymentRepository.findByPaymentId(paymentId).orElse(null);
        if (payment == null) {
            log.warn("Payment not found for result event: {}", paymentId);
            return;
        }
        payment.setStatus(status);
        paymentRepository.save(payment);
    }
}
