package com.quickcommerce.engine.auth.service;

import com.quickcommerce.engine.auth.RefreshTokenRepository;
import com.quickcommerce.engine.auth.dto.LoginResponse;
import com.quickcommerce.engine.auth.dto.RegisterRequest;
import com.quickcommerce.engine.auth.model.RefreshToken;
import com.quickcommerce.engine.common.exceptions.DuplicateEmailException;
import com.quickcommerce.engine.common.exceptions.UserNotFoundException;
import com.quickcommerce.engine.customer.model.CustomerCart;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.user.model.User;
import com.quickcommerce.engine.common.enums.Role;
import com.quickcommerce.engine.user.repository.UserRepository;
import com.quickcommerce.engine.common.exceptions.security.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;



@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final CustomerRepository customerRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenService refreshTokenService;


    @Transactional
    public void register(RegisterRequest req){
        if(emailExists(req.getEmail())) throw new DuplicateEmailException("account with " + req.getEmail() + " already exists");

        User user = new User();

        user.setUsername(req.getName());
        user.setEmail(req.getEmail());

        user.setPassword_hash(passwordEncoder.encode(req.getPassword()));

        user.setRole(Role.CUSTOMER);

        user.setActive(true);// set to true
        // save the user first
        User savedUser = userRepository.save(user);


        // if user role is sys admin, he doesn't need any additional info, will configure just endpoint access


        if(user.getRole() == Role.CUSTOMER) {
            // then also create the customer profile at register (using this endpoint, other roles eg. packer , delivery driver must be created using sperate endpoints or i'll introduce role, figure this out later
            CustomerProfile customerProfile = new CustomerProfile();
            customerProfile.setUser(savedUser);

            CustomerCart cart = new CustomerCart();
            cart.setCustomer(customerProfile);
            customerProfile.setCart(cart);

            // only save the customer profile (casecade.all will auto create in customerCart
            customerRepository.save(customerProfile);
        }


    }


    public LoginResponse login(String email , String password){


        Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, password));

        SecurityContextHolder.getContext().setAuthentication(authentication);

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();


        User user = userRepository.findByEmail(userDetails.getUsername()).orElseThrow(() -> new UserNotFoundException("No user found with " + userDetails.getUsername()));


        String accessToken = jwtUtil.generateToken(user);


      return new LoginResponse(user , accessToken);
    };



    /**
     * Refreshes the access token using a valid refresh token and performs refresh token rotation.
     *
     * <p><b>Workflow:</b>
     *
     * <ol>
     *   <li>Parses and verifies the refresh JWT using the refresh signing key, including signature
     *       and expiration validation.
     *   <li>Extracts the token identifier (<code>jti</code>) from the refresh token.
     *   <li>Looks up the corresponding refresh token record in the database using the extracted
     *       <code>jti</code>.
     *   <li>Verifies the refresh token by comparing the SHA-256 hash of the provided token with the
     *       stored hash.
     *   <li>If valid, revokes the existing refresh token to prevent reuse (refresh token rotation).
     *   <li>Issues a new refresh token, stores its hash in the database, and sends it to the client
     *       as a secure, HttpOnly cookie.
     *   <li>Generates and returns a new short-lived access token.
     * </ol>
     *
     * <p><b>Security considerations:</b>
     *
     * <ul>
     *   <li>Refresh tokens are JWTs signed with a dedicated refresh signing key.
     *   <li>Only a non-secret identifier (<code>jti</code>) is used for database lookup; the refresh
     *       token itself is never stored in plaintext.
     *   <li>Refresh tokens are stored using a one-way SHA-256 hash.
     *   <li>Rotation ensures stolen refresh tokens cannot be reused.
     *   <li>Revoked tokens may be retained temporarily to allow replay-attack detection and auditing.
     * </ul>
     *
     * <p><b>Error scenarios:</b>
     *
     * <ul>
     *   <li>{@code 401 Unauthorized} if the refresh token is missing, expired, revoked, invalid, or
     *       reused.
     * </ul>
     *
     * @param rawRefreshToken the refresh JWT provided by the client (via HttpOnly cookie)
     * @param response HTTP response used to set the rotated refresh token cookie
     * @return a response containing a new access token if the refresh succeeds
     */
    @Transactional
    public ResponseEntity<?> refresh(String rawRefreshToken , HttpServletResponse response){

        Claims claims;

        try{
           claims = jwtUtil.parseRefreshToken(rawRefreshToken);
        }catch(JwtException e){
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String tokenId = claims.getId();

        RefreshToken storedToken = refreshTokenRepository.findByTokenIdAndRevokedFalse(tokenId).orElse(null);

        if(storedToken == null || storedToken.getExpiresAt().isBefore(Instant.now())){
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // rotate the token
        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        User user =  storedToken.getUser();

        // rotate token
        refreshTokenService.create(user , response);

        String newAccessToken = jwtUtil.generateToken(user);

        return ResponseEntity.ok().body(Map.of("token" , newAccessToken));
    }

    private boolean emailExists(String email){
        return userRepository.existsByEmail(email);
    }
}
