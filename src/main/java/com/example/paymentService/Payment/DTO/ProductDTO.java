package com.example.paymentService.Payment.DTO;

import com.example.paymentService.Payment.DTO.enums.ProductType;

public record ProductDTO(
//        int price,
        String productID,
        int quantity,
        ProductType produceType
        //        String name
) {
}
