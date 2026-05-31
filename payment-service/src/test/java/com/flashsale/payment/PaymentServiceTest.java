package com.flashsale.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashsale.payment.client.OrderClient;
import com.flashsale.payment.dto.CreatePaymentRequest;
import com.flashsale.payment.dto.OrderDto;
import com.flashsale.payment.entity.Payment;
import com.flashsale.payment.enums.PaymentStatus;
import com.flashsale.payment.exception.*;
import com.flashsale.payment.kafka.PaymentProducer;
import com.flashsale.payment.repository.PaymentRepository;
import com.flashsale.payment.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private OrderClient orderClient;
    @Mock private PaymentProducer paymentProducer;
    @Mock private ObjectMapper objectMapper;

    @InjectMocks
    private PaymentService paymentService;

    private CreatePaymentRequest request;
    private OrderDto pendingOrder;

    @BeforeEach
    void setUp() throws Exception {
        request = new CreatePaymentRequest();
        request.setOrderId("ORD-1001");
        request.setAmount(200000L);
        request.setPaymentMethod("UPI");

        pendingOrder = new OrderDto();
        pendingOrder.setOrderId("ORD-1001");
        pendingOrder.setTotalAmount(200000L);
        pendingOrder.setStatus("PAYMENT_PENDING");

        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
    }

    @Test
    void initiatePayment_throwsIdempotencyConflict_whenPayloadDiffers() {
        Payment existing = Payment.builder()
            .paymentId("PAY-1").idempotencyKey("KEY-1")
            .idempotencyPayloadHash("other-hash").status(PaymentStatus.PENDING).build();
        when(paymentRepository.findByIdempotencyKey("KEY-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> paymentService.initiatePayment("KEY-1", request))
            .isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void initiatePayment_throwsDuplicatePayment_whenOrderAlreadyPaid() {
        when(paymentRepository.findByIdempotencyKey("KEY-1")).thenReturn(Optional.empty());
        when(paymentRepository.findByOrderId("ORD-1001")).thenReturn(Optional.of(new Payment()));

        assertThatThrownBy(() -> paymentService.initiatePayment("KEY-1", request))
            .isInstanceOf(DuplicatePaymentException.class);
    }

    @Test
    void initiatePayment_throwsInvalidOrderState_whenOrderNotPending() {
        pendingOrder.setStatus("CONFIRMED");
        when(paymentRepository.findByIdempotencyKey("KEY-1")).thenReturn(Optional.empty());
        when(paymentRepository.findByOrderId("ORD-1001")).thenReturn(Optional.empty());
        when(orderClient.getOrder("ORD-1001")).thenReturn(pendingOrder);

        assertThatThrownBy(() -> paymentService.initiatePayment("KEY-1", request))
            .isInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    void initiatePayment_throwsInvalidAmount_whenAmountMismatch() {
        request.setAmount(999L);
        when(paymentRepository.findByIdempotencyKey("KEY-1")).thenReturn(Optional.empty());
        when(paymentRepository.findByOrderId("ORD-1001")).thenReturn(Optional.empty());
        when(orderClient.getOrder("ORD-1001")).thenReturn(pendingOrder);

        assertThatThrownBy(() -> paymentService.initiatePayment("KEY-1", request))
            .isInstanceOf(InvalidPaymentAmountException.class);
    }
}
