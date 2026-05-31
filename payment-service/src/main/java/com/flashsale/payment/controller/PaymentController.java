package com.flashsale.payment.controller;

import com.flashsale.payment.dto.CreatePaymentRequest;
import com.flashsale.payment.dto.PaymentResponse;
import com.flashsale.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Payment management")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    @Operation(summary = "Initiate payment for an order")
    public ResponseEntity<PaymentResponse> initiate(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody CreatePaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(paymentService.initiatePayment(idempotencyKey, request));
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Get payment by paymentId")
    public ResponseEntity<PaymentResponse> get(@PathVariable("paymentId") String paymentId) {
        return ResponseEntity.ok(paymentService.getPayment(paymentId));
    }
}
