package com.example.paymentService.Payment.DTO;

public sealed interface ApiResponse
        permits PaymentFlightDTO, PaymentSSRDTO, PaymentSeatDTO {
}
