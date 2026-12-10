package com.quickcommerce.engine.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class TokenHashUtil {

    private TokenHashUtil(){}

    public static String sha256(String refreshToken){

        try{
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashByte = digest.digest(refreshToken.getBytes(StandardCharsets.UTF_8));

            return  HexFormat.of().formatHex(hashByte);
        }catch(NoSuchAlgorithmException ex){
            throw new IllegalStateException("SHA-256 not available" , ex);
        }

    }
}
