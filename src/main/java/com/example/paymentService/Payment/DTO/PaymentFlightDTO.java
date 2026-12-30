package com.example.paymentService.Payment.DTO;

import com.example.paymentService.Payment.service.ProductService;

import java.math.BigDecimal;

public record PaymentFlightDTO(
        Long id,
        String flightNumber,
        BasePriceDTO[] basePrice
) implements ApiResponse {
}
