package com.quickcommerce.engine.common.enums;

public enum Role {
    CUSTOMER,
    STORE_MANAGER,
    PACKER,
    DELIVERY_PARTNER,
    SYSTEM_ADMIN;


    public static Role fromString(String roleStr) {
        if (roleStr == null || roleStr.isBlank()) {
            return CUSTOMER; // BY DEFAULT CUSTOMER
        }
        try {
            return Role.valueOf(roleStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role provided: " + roleStr);
        }
    }
}
