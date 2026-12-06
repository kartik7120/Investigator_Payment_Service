package com.example.paymentService.Payment.DTO;

import java.math.BigDecimal;

public record PaymentSSRDTO(
        Long id,
        BigDecimal price,
        String ssrType
) implements ApiResponse {
}
