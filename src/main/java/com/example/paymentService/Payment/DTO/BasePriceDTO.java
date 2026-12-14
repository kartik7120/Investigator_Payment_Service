package com.example.paymentService.Payment.DTO;

import com.example.paymentService.Payment.DTO.enums.FareType;

import java.math.BigDecimal;

public record BasePriceDTO(
        FareType fareType,
        BigDecimal basePrice,
        BigDecimal currentPrice
) {
}
