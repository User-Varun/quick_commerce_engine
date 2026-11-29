package com.quickcommerce.engine.customer.dto;

public record GetProductsResponse(
        long darkStoreId,
        long productId,
        String name,
        double price,
        String category,
        Integer onHandQuantity,
        Integer reservedQuantity
)  {
}
