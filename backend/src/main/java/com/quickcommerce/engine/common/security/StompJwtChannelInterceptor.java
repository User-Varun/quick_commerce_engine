package com.quickcommerce.engine.common.security;

import com.quickcommerce.engine.auth.service.MyUserDetailsService;
import com.quickcommerce.engine.common.exceptions.security.JwtUtil;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StompJwtChannelInterceptor implements ChannelInterceptor {

    private final JwtUtil jwtUtil;
    private final MyUserDetailsService userDetailsService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
        if (accessor.getCommand() == null) {
            return message;
        }

        if (accessor.getCommand() == StompCommand.CONNECT) {
            authenticate(accessor);
        } else if (accessor.getCommand() == StompCommand.SUBSCRIBE) {
            Authentication authentication = (Authentication) accessor.getUser();
            if (authentication == null
                    || authentication.getAuthorities().stream()
                    .noneMatch(authority -> authority.getAuthority().equals("ROLE_CUSTOMER"))
                    || !"/user/queue/orders".equals(accessor.getDestination())) {
                throw new MessageDeliveryException("Subscription is not allowed.");
            }
        } else if (accessor.getCommand() == StompCommand.SEND) {
            throw new MessageDeliveryException("Client messages are not supported.");
        }

        return MessageBuilder.createMessage(message.getPayload(), accessor.getMessageHeaders());
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessageDeliveryException("A bearer access token is required.");
        }

        try {
            String email = jwtUtil.extractEmail(header.substring(7));
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);
            Authentication authentication = new UsernamePasswordAuthenticationToken(
                    userDetails,
                    null,
                    userDetails.getAuthorities());
            if (authentication.getAuthorities().stream()
                    .noneMatch(authority -> authority.getAuthority().equals("ROLE_CUSTOMER"))) {
                throw new MessageDeliveryException("Only customers can subscribe to order updates.");
            }
            accessor.setUser(authentication);
        } catch (JwtException exception) {
            throw new MessageDeliveryException("Invalid or expired access token.");
        }
    }
}
