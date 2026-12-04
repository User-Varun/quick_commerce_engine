package com.quickcommerce.engine.customer.dto;

import lombok.Data;

@Data
public class GetProductsResponse {

    private long darkStoreId;
    private long productId;
    private String name;
    private double price;
    private String category;
    private int onHandQuantity;
    private int reservedQuantity;
    private int availableQuantity;

}
