package com.example.paymentService.Payment.DTO;

import java.math.BigDecimal;

public record BookingSeatDTO(
        Long id,
        Long seatId,
        String seatNumber,
        String seatClass,
        Integer seatRow,
        Integer seatColumn,
        BigDecimal seatPrice,
        String seatPaymentId
) {}