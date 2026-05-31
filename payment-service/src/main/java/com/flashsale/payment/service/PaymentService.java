package com.flashsale.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flashsale.common.event.PaymentRequestedEvent;
import com.flashsale.payment.client.OrderClient;
import com.flashsale.payment.dto.CreatePaymentRequest;
import com.flashsale.payment.dto.OrderDto;
import com.flashsale.payment.dto.PaymentResponse;
import com.flashsale.payment.entity.Payment;
import com.flashsale.payment.enums.PaymentStatus;
import com.flashsale.payment.exception.*;
import com.flashsale.payment.kafka.PaymentProducer;
import com.flashsale.payment.repository.PaymentRepository;
import com.flashsale.payment.util.HashUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderClient orderClient;
    private final PaymentProducer paymentProducer;
    private final ObjectMapper objectMapper;

    @Transactional
    public PaymentResponse initiatePayment(String idempotencyKey, CreatePaymentRequest request) {
        String payloadHash = hash(request);

        Payment existing = paymentRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            if (!existing.getIdempotencyPayloadHash().equals(payloadHash)) {
                throw new IdempotencyConflictException("Idempotency key reused with different payload");
            }
            return toResponse(existing);
        }

        if (paymentRepository.findByOrderId(request.getOrderId()).isPresent()) {
            throw new DuplicatePaymentException("Payment already exists for order: " + request.getOrderId());
        }

        OrderDto order = orderClient.getOrder(request.getOrderId());
        if (order == null) {
            throw new PaymentNotFoundException("Order not found: " + request.getOrderId());
        }

        if (!"PAYMENT_PENDING".equals(order.getStatus())) {
            throw new InvalidOrderStateException("Order is not in PAYMENT_PENDING state");
        }

        if (!order.getTotalAmount().equals(request.getAmount())) {
            throw new InvalidPaymentAmountException("Payment amount does not match order total");
        }

        Payment payment = Payment.builder()
            .orderId(request.getOrderId())
            .amount(request.getAmount())
            .paymentMethod(request.getPaymentMethod())
            .status(PaymentStatus.PENDING)
            .idempotencyKey(idempotencyKey)
            .idempotencyPayloadHash(payloadHash)
            .build();

        Payment saved = paymentRepository.save(payment);
        saved.setPaymentId("PAY-" + saved.getId());
        saved = paymentRepository.save(saved);

        paymentProducer.publishPaymentRequested(PaymentRequestedEvent.builder()
            .paymentId(saved.getPaymentId())
            .orderId(saved.getOrderId())
            .amount(saved.getAmount())
            .paymentMethod(saved.getPaymentMethod())
            .forceStatus(request.getForceStatus())
            .build());

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(String paymentId) {
        return toResponse(paymentRepository.findByPaymentId(paymentId)
            .orElseThrow(() -> new PaymentNotFoundException("Payment not found: " + paymentId)));
    }

    public PaymentResponse toResponse(Payment p) {
        return PaymentResponse.builder()
            .paymentId(p.getPaymentId())
            .orderId(p.getOrderId())
            .amount(p.getAmount())
            .paymentMethod(p.getPaymentMethod())
            .status(p.getStatus())
            .createdAt(p.getCreatedAt())
            .build();
    }

    private String hash(Object obj) {
        try {
            return HashUtil.sha256(objectMapper.writeValueAsString(obj));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Serialization failed", e);
        }
    }
}
