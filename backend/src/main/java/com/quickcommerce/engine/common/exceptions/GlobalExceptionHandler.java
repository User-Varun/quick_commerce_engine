package com.quickcommerce.engine.common.exceptions;


import com.quickcommerce.engine.common.dto.ApiErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message, Instant.now()));
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicateEmail(DuplicateEmailException ex){
        return error(HttpStatus.CONFLICT , "Email Already exists" , "Registration failed");
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleUserNotFound(UserNotFoundException ex){
        return error(HttpStatus.NOT_FOUND , "RESOURCE_NOT_FOUND" , "user not found with id " + ex.getMessage());
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleProductNotFound(ProductNotFoundException ex){
        return error(HttpStatus.NOT_FOUND , "RESOURCE_NOT_FOUND" , "product not found with id " +ex.getMessage());
    }

    @ExceptionHandler(InvalidQuantityException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidQuantity(InvalidQuantityException ex){
        return error(HttpStatus.BAD_REQUEST , "INVALID_PARAMETER" , "invalid quantity "+ex.getMessage());
    }

    @ExceptionHandler(CartNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCartNotFound(CartNotFoundException ex){
        return error(HttpStatus.NOT_FOUND , "NOT_FOUND" , "cart not found for the customer "+ex.getMessage());
    }

    @ExceptionHandler(DarkstoreNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleDarkstoreNotFound(DarkstoreNotFoundException ex){
        return error(HttpStatus.NOT_FOUND , "NOT_FOUND" , "Darkstore not found  "+ex.getMessage());
    }


    @ExceptionHandler(InventoryItemNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleInventoryItemNotFound(InventoryItemNotFoundException ex){
        return error(HttpStatus.NOT_FOUND , "NOT_FOUND" , "No items found in the darkstore "+ex.getMessage());
    }


    @ExceptionHandler(JwtAuthException.class)
    public ResponseEntity<ApiErrorResponse> handleJwtAuthException(JwtAuthException ex){
        return error(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", ex.getMessage());
    }

    @ExceptionHandler(CustomerAddressNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCustomerAddressNotFound(CustomerAddressNotFoundException ex){
        return error(HttpStatus.NOT_FOUND , "NOT_FOUND" , ex.getMessage());
    }

    @ExceptionHandler(CustomerAddressLimitException.class)
    public ResponseEntity<ApiErrorResponse> handleCustomerAddressLimit(CustomerAddressLimitException ex) {
        return error(HttpStatus.CONFLICT, "ADDRESS_LIMIT_REACHED", ex.getMessage());
    }



    @ExceptionHandler(CustomerNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCustomerNotFound(CustomerNotFoundException ex){
        return error(HttpStatus.NOT_FOUND , "NOT_FOUND" , ex.getMessage());
    }


    @ExceptionHandler(OutOfStockException.class)
    public ResponseEntity<ApiErrorResponse> handleOutOfStock(OutOfStockException ex){
        return error(HttpStatus.CONFLICT , "OUT_OF_STOCK" , ex.getMessage());
    }

    @ExceptionHandler(InvalidArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidArgument(InvalidArgumentException ex){
        return error(HttpStatus.BAD_REQUEST , "INVALID_ARGUMENT" , ex.getMessage());
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ApiErrorResponse> handleInSufficientStock(InsufficientStockException ex){
        return error(HttpStatus.BAD_REQUEST , "INSUFFICIENT_STOCK" , ex.getMessage());
    }


}
