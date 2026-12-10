package com.quickcommerce.engine.auth.service;

import com.quickcommerce.engine.auth.RefreshTokenRepository;
import com.quickcommerce.engine.auth.dto.RegisterRequest;
import com.quickcommerce.engine.common.enums.Role;
import com.quickcommerce.engine.common.exceptions.security.JwtUtil;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.user.model.User;
import com.quickcommerce.engine.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceRegistrationTest {

    @Test
    void publicRegistrationAlwaysCreatesCustomerEvenIfRoleWasSubmitted() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        CustomerRepository customerRepository = mock(CustomerRepository.class);
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthService authService = new AuthService(
                userRepository,
                passwordEncoder,
                mock(AuthenticationManager.class),
                mock(JwtUtil.class),
                customerRepository,
                mock(RefreshTokenRepository.class),
                mock(RefreshTokenService.class));
        RegisterRequest request = new RegisterRequest();
        request.setName("Customer");
        request.setEmail("customer@example.test");
        request.setPassword("password");
        request.setRole("SYSTEM_ADMIN");

        authService.register(request);

        var savedUser = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUser.capture());
        assertEquals(Role.CUSTOMER, savedUser.getValue().getRole());
        verify(customerRepository).save(any(CustomerProfile.class));
    }
}
