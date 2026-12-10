package com.quickcommerce.engine.auth;

import com.quickcommerce.engine.auth.dto.LoginRequest;
import com.quickcommerce.engine.auth.dto.LoginResponse;
import com.quickcommerce.engine.auth.dto.RegisterRequest;
import com.quickcommerce.engine.auth.service.AuthService;
import com.quickcommerce.engine.auth.service.RefreshTokenService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;

    /**
     * Public self-registration always creates a customer account.
     */
    @PostMapping("/register")
    public ResponseEntity<String> register(@Valid @RequestBody RegisterRequest req){
        authService.register(req);
        return  ResponseEntity.ok("user registered successfully!");
    }


    /**
     *   Authenticates a user using username and password.
     *
     *                     On successful authentication:
     *                     - A short-lived access token (JWT) is returned in the response body.
     *                     - A long-lived refresh token (JWT) is issued and stored in an HttpOnly, secure cookie.
     *
     *                     Security details:
     *                     - Credentials are validated using Spring Security's AuthenticationManager.
     *                     - Access tokens are stateless and short-lived.
     *                     - Refresh tokens are JWTs containing a unique identifier (jti), stored hashed in the database.
     *                     - Refresh tokens are rotated on use and can be revoked server-side.
     * @param req - login req
     * @param response - res
     * @return username,email,token
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req , HttpServletResponse response){
        LoginResponse result = authService.login(req.getEmail() , req.getPassword());

        refreshTokenService.create(result.user() , response);

        return ResponseEntity.ok(Map.of(
                "username" , result.user().getUsername() ,
                "email" , result.user().getEmail(),
                "role", result.user().getRole().name(),
                "token" , result.accessToken()
                ));
    }

    /**
     *  Issues a new access token using a valid refresh token provided via an HttpOnly cookie.
     *
     *                     Refresh workflow:
     *                     - The refresh token JWT is validated (signature and expiration).
     *                     - The token identifier (jti) is extracted from the JWT.
     *                     - The corresponding refresh token record is looked up in the database.
     *                     - The stored hash is verified and the token is revoked to prevent reuse.
     *                     - A new refresh token is generated, stored, and sent as a secure cookie.
     *                     - A new short-lived access token is returned in the response body.
     *
     *                     Security guarantees:
     *                     - Refresh tokens are rotated on every successful refresh.
     *                     - Revoked or reused refresh tokens are rejected.
     *                     - Refresh tokens are never stored in plaintext.
     *
     *                     Returns 401 if the refresh token is missing, invalid, expired, revoked, or reused.
     * @param refreshToken - http only cookie stored at client
     * @param httpServletResponse - response
     * @return new access token
     */
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@CookieValue(name = "refresh_token")  String refreshToken  , HttpServletResponse httpServletResponse){

        if(refreshToken == null){
            return ResponseEntity.status(401).build();
        }

        return authService.refresh(refreshToken , httpServletResponse);
    }
}
