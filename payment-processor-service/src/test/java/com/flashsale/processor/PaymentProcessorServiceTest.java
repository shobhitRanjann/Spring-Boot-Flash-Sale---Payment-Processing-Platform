package com.flashsale.processor;

import com.flashsale.common.event.PaymentRequestedEvent;
import com.flashsale.common.event.PaymentResultEvent;
import com.flashsale.processor.producer.PaymentResultProducer;
import com.flashsale.processor.service.PaymentProcessorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentProcessorServiceTest {

    @Mock private PaymentResultProducer producer;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;

    @InjectMocks
    private PaymentProcessorService processorService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    @Test
    void process_skipsDuplicate_whenAlreadyProcessed() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any())).thenReturn(false);
        PaymentRequestedEvent event = PaymentRequestedEvent.builder()
            .paymentId("PAY-1").orderId("ORD-1").amount(100L).build();

        processorService.process(event);

        verifyNoInteractions(producer);
    }

    @Test
    void process_publishesSuccess_whenForceStatusSuccess() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
        PaymentRequestedEvent event = PaymentRequestedEvent.builder()
            .paymentId("PAY-1").orderId("ORD-1").amount(100L).forceStatus("SUCCESS").build();

        processorService.process(event);

        ArgumentCaptor<PaymentResultEvent> captor = ArgumentCaptor.forClass(PaymentResultEvent.class);
        verify(producer).publishSuccess(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("SUCCESS");
        verify(producer, never()).publishFailed(any());
    }

    @Test
    void process_publishesFailed_whenForceStatusFailed() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
        PaymentRequestedEvent event = PaymentRequestedEvent.builder()
            .paymentId("PAY-1").orderId("ORD-1").amount(100L).forceStatus("FAILED").build();

        processorService.process(event);

        ArgumentCaptor<PaymentResultEvent> captor = ArgumentCaptor.forClass(PaymentResultEvent.class);
        verify(producer).publishFailed(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("FAILED");
        verify(producer, never()).publishSuccess(any());
    }
}
