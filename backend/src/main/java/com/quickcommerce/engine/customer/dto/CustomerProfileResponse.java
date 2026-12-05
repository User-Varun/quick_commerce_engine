package com.quickcommerce.engine.customer.dto;

import java.util.List;

public record CustomerProfileResponse(
        String username,
        String email,
        CustomerDefaultAddressResponse defaultAddress,
        List<CustomerAddressResponse> addresses
) {
}
