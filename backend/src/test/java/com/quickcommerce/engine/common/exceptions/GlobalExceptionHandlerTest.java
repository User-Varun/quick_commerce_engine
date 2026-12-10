package com.quickcommerce.engine.common.exceptions;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    @Test
    void mapsJwtAuthExceptionToUnauthorized() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                handler.handleJwtAuthException(new JwtAuthException("Expired or invalid token")).getStatusCode());
    }
}
