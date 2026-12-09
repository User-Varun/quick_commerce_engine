package com.quickcommerce.engine.darkstore.dto;

import lombok.Data;

@Data
public class AddProductResponseDTO {
    private long productId;
    private long darkstoreId;
    private String name;
    private String onHandQuantity;
    private double price;

}
