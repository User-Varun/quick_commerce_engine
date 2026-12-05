package com.quickcommerce.engine.customer.dto;

public record CustomerAddressResponse(
        Long id,
        double latitude,
        double longitude,
        boolean isDefault
) {
}
