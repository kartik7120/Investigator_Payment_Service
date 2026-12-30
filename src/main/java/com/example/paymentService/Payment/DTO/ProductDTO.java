package com.example.paymentService.Payment.DTO;

import com.example.paymentService.Payment.DTO.enums.FareType;
import com.example.paymentService.Payment.DTO.enums.ProductType;

public record ProductDTO(
//        int price,
        String productID,
        int quantity,
        ProductType productType,
        FareType fareType
        //        String name
) {
}
