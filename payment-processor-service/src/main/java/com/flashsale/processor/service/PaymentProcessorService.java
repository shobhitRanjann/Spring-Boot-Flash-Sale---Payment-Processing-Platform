package com.flashsale.processor.service;

import com.flashsale.common.event.PaymentRequestedEvent;
import com.flashsale.common.event.PaymentResultEvent;
import com.flashsale.processor.producer.PaymentResultProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentProcessorService {

    private final PaymentResultProducer producer;
    private final StringRedisTemplate redisTemplate;
    private final Random random = new Random();

    private static final String PROCESSED_KEY_PREFIX = "processed:payment:";

    public void process(PaymentRequestedEvent event) {
        String redisKey = PROCESSED_KEY_PREFIX + event.getPaymentId();

        Boolean isNew = redisTemplate.opsForValue().setIfAbsent(redisKey, "1", Duration.ofHours(24));
        if (!Boolean.TRUE.equals(isNew)) {
            log.info("Duplicate event skipped for paymentId: {}", event.getPaymentId());
            return;
        }

        boolean success = determineOutcome(event.getForceStatus());
        log.info("Processing payment {} — outcome: {}", event.getPaymentId(), success ? "SUCCESS" : "FAILED");

        PaymentResultEvent result = PaymentResultEvent.builder()
            .paymentId(event.getPaymentId())
            .orderId(event.getOrderId())
            .amount(event.getAmount())
            .status(success ? "SUCCESS" : "FAILED")
            .build();

        if (success) {
            producer.publishSuccess(result);
        } else {
            producer.publishFailed(result);
        }
    }

    private boolean determineOutcome(String forceStatus) {
        if ("SUCCESS".equalsIgnoreCase(forceStatus)) return true;
        if ("FAILED".equalsIgnoreCase(forceStatus)) return false;
        return random.nextInt(100) < 80;
    }
}
