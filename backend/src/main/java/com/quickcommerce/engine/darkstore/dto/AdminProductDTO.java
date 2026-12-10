package com.quickcommerce.engine.darkstore.dto;

public record AdminProductDTO(
        long id,
        long darkStoreId,
        String darkStoreName,
        String name,
        int onHandQuantity,
        int reservedQuantity,
        double price,
        boolean active) {
}
