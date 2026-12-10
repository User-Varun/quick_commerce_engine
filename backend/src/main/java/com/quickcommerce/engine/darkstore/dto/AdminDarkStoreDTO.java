package com.quickcommerce.engine.darkstore.dto;

import java.math.BigDecimal;

public record AdminDarkStoreDTO(
        long id,
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        int deliveryRadiusMeters,
        boolean active) {
}
