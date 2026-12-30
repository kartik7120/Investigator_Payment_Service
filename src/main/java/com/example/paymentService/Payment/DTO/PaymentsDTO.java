package com.example.paymentService.Payment.DTO;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentsDTO {

    private Long id;
    private String email;
    private String paymentId;
    private BigDecimal amount;
    private BigDecimal discountAmount;
    private String paymentStatus;
    private String sessionID;
    private String idempotencyKey;
}