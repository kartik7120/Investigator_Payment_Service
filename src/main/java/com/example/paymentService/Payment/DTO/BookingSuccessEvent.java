package com.example.paymentService.Payment.DTO;

public record BookingSuccessEvent(String eventId,
                                  String paymentId,
                                  String idempotencyKey) {
}
