package com.flashsale.processor.consumer;

import com.flashsale.common.event.PaymentRequestedEvent;
import com.flashsale.processor.service.PaymentProcessorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentRequestedConsumer {

    private final PaymentProcessorService processorService;

    @RetryableTopic(
        attempts = "3",
        backoff = @Backoff(delay = 2000),
        retryTopicSuffix = ".retry",
        dltTopicSuffix = ".dlq",
        autoCreateTopics = "false"
    )
    @KafkaListener(
        topics = "${kafka.topics.payment-requested}",
        groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consume(PaymentRequestedEvent event) {
        log.info("Received payment.requested for paymentId: {}", event.getPaymentId());
        processorService.process(event);
    }

    @DltHandler
    public void onDlt(PaymentRequestedEvent event) {
        log.error("Moved to DLQ after retries exhausted for paymentId: {}", event.getPaymentId());
    }
}
