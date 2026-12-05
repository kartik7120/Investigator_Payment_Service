package com.example.paymentService.Payment.DTO;

import java.math.BigDecimal;

public record PaymentFlightDTO(
        Long id,
        String name,
        BigDecimal price
) {
}
