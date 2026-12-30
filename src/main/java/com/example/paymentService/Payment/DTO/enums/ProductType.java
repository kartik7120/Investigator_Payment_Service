package com.example.paymentService.Payment.DTO.enums;

public enum ProductType {

    FLIGHT("flight"),
    SEAT("seat"),
    SSR("ssr");

    public String name;

    ProductType(String ssr) {
        this.name = ssr;
    }

    public String getName() {
        return name;
    }
}
