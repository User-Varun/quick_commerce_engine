package com.quickcommerce.engine.common.exceptions;

public class CustomerAddressLimitException extends RuntimeException {
    public CustomerAddressLimitException(String message) {
        super(message);
    }
}
