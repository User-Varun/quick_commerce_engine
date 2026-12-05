package com.quickcommerce.engine.customer.dto;

public record CustomerDefaultAddressResponse(
        Long id,
        double latitude,
        double longitude
) {
}
