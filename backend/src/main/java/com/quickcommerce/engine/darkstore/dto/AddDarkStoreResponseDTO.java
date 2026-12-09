package com.quickcommerce.engine.darkstore.dto;

import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@RequiredArgsConstructor
public class AddDarkStoreResponseDTO {

    private long darkStoreId;

    public AddDarkStoreResponseDTO(long darkStoreId){
        this.darkStoreId = darkStoreId;
    }

}
