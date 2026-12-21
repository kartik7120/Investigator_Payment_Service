package com.example.paymentService.Payment.DTO;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

public record BookingConfirmedDTO(

        Long id,
        String pnr,

        // Customer details
        CustomerDTO customer,

        // Flight details
        FlightDTO flight,

        // Purchased seats
        // Payment details
        PaymentDTO payment,

        // Purchased SSRs
        List<BookingSSRDTO> bookingSsrs,

        // Booking details
        String status,

        List<BookingSeatDTO> seats

) {

    public record CustomerDTO(
            Long userId,
            String firstName,
            String lastName,
            String email,
            String phone
    ) {
    }

    public record FlightDTO(
            Long flightId
            // Add flightNumber, source, destination,
            // departureTime and arrivalTime
    ) {
    }

    public record SeatDTO(
            Long seatId
            // Add seatNumber, seatClass, etc.
    ) {
    }

    public record PaymentDTO(
            String paymentId,
            BigDecimal totalAmount,
            String currency
    ) {
    }

    public record BookingSSRDTO(
            Long id
            // Add SSR name, type, quantity and price
    ) {
    }
}
