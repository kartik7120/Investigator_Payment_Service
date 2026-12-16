package com.example.paymentService.Payment.DTO;

public record PaymentStatusRequest(String idempotentKey) {
}