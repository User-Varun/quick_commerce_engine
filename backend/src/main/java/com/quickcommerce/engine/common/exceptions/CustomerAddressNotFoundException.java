package com.quickcommerce.engine.common.exceptions;

public class CustomerAddressNotFoundException extends RuntimeException{
    public CustomerAddressNotFoundException(String message){
        super(message);
    }
}
