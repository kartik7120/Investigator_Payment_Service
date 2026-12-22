package com.example.paymentService.Payment.DTO;

public record BookingFailedDTO(String paymentID, String idempotentKey) {
}
