package com.quickcommerce.engine.common.security;

import com.quickcommerce.engine.common.exceptions.security.JwtUtil;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JwtAuthFilterTest {

    private JwtUtil jwtUtil;
    private JwtAuthFilter filter;

    @BeforeEach
    void setUp() {
        jwtUtil = mock(JwtUtil.class);
        filter = new JwtAuthFilter(jwtUtil, mock(UserDetailsService.class));
    }

    @Test
    void returnsUnauthorizedForInvalidAccessToken() throws Exception {
        when(jwtUtil.extractEmail("expired-token")).thenThrow(new JwtException("expired"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/customer/profile");
        request.addHeader("Authorization", "Bearer expired-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        boolean[] chainInvoked = {false};
        FilterChain chain = (req, res) -> chainInvoked[0] = true;

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertFalse(chainInvoked[0]);
    }

    @Test
    void bypassesAccessTokenValidationForRefreshEndpoint() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/auth/refresh");
        request.addHeader("Authorization", "Bearer expired-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        boolean[] chainInvoked = {false};
        FilterChain chain = (req, res) -> chainInvoked[0] = true;

        filter.doFilter(request, response, chain);

        assertTrue(chainInvoked[0]);
        verifyNoInteractions(jwtUtil);
    }
}
