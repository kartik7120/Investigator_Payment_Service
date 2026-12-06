package com.example.paymentService.Payment.DTO;

public record PaymentSeatDTO(
        Long id,
        Integer price,
        String seatName
) implements ApiResponse {
}
