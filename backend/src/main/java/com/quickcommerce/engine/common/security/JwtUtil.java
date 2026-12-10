package com.quickcommerce.engine.common.exceptions.security;


import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.user.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

@Component
public class JwtUtil {

    private final SecretKey SECRET_KEY;

    private final SecretKey REFRESH_KEY;

    long EXPIRATION_TIME = 1000 * 60 * 15;

    public JwtUtil(@Value("${jwt.secret}")  String secret , @Value("${jwt.refreshSecret}")  String refreshToken) {
        this.SECRET_KEY = Keys.hmacShaKeyFor(secret.getBytes());
        this.REFRESH_KEY = Keys.hmacShaKeyFor(refreshToken.getBytes());

    }



    /**
     * Generates a signed JWT token for the given user. The token is signed with the {@link
     * #SECRET_KEY} using HS256.
     *
     * @param user the user entity containing username and role
     * @return a signed JWT token string
     */
    public String generateToken(User user){
            return Jwts.builder()
                    .setSubject(user.getEmail())
                    .claim("userId" , user.getId())
                    .setIssuedAt(new Date())
                    .setExpiration(new Date(System.currentTimeMillis() + EXPIRATION_TIME))
                    .signWith(SECRET_KEY)
                    .compact();
    }


    /**
     * Extracts the email (subject) from the provided JWT token.
     *
     * <p>This method also validates the token's signature using the {@link #SECRET_KEY}. If the token
     * is invalid or expired, parsing will throw an exception.
     *
     * @param token the JWT token string
     * @return the username (subject) embedded in the token
     * @throws io.jsonwebtoken.JwtException if token parsing or validation fails
     */
    public String extractEmail(String token){
        return Jwts.parserBuilder()
                .setSigningKey(SECRET_KEY) // set key to verify token
                .build()
                .parseClaimsJws(token)// parse and validate token
                .getBody()
                .getSubject(); // return subject (email)
    }


    /**
     * Generates a signed refresh token JWT for the given user.
     *
     * <p>The refresh token:
     *
     * <ul>
     *   <li>Uses the user's ID as the subject (<code>sub</code>).
     *   <li>Includes a unique token identifier (<code>jti</code>) used for refresh token rotation and
     *       revocation.
     *   <li>Has a long expiration time.
     *   <li>Is signed using a dedicated refresh-token signing key.
     * </ul>
     *
     * @param user the authenticated user
     * @param tokenId the unique refresh token identifier (jti)
     * @return a signed refresh token JWT
     */
    public String generateRefreshToken(User user , String tokenId){

        Instant now = Instant.now();
        Instant expiry = now.plus(30, ChronoUnit.DAYS);


        return Jwts.builder()
                .setSubject(String.valueOf(user.getId()))
                .setId(tokenId) // jti
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(expiry))
                .signWith(REFRESH_KEY, SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims parseRefreshToken(String token){
          return Jwts.parserBuilder().setSigningKey(REFRESH_KEY).build().parseClaimsJws(token).getBody();
    }
}
