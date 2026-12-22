package com.example.paymentService.Payment.DTO;

import java.util.UUID;

public record BookingSuccessEvent(UUID eventId,
                                  Long paymentId,
                                  String idempotencyKey) {
}
