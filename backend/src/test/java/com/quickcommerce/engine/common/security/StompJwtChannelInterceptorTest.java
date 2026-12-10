package com.quickcommerce.engine.common.security;

import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.auth.service.MyUserDetailsService;
import com.quickcommerce.engine.common.enums.Role;
import com.quickcommerce.engine.common.exceptions.security.JwtUtil;
import com.quickcommerce.engine.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StompJwtChannelInterceptorTest {

    private JwtUtil jwtUtil;
    private MyUserDetailsService userDetailsService;
    private StompJwtChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        jwtUtil = mock(JwtUtil.class);
        userDetailsService = mock(MyUserDetailsService.class);
        interceptor = new StompJwtChannelInterceptor(jwtUtil, userDetailsService);

        User user = new User();
        user.setUsername("STOMP customer");
        user.setEmail("stomp-customer@example.test");
        user.setPassword_hash("test-hash");
        user.setRole(Role.CUSTOMER);
        user.setActive(true);
        when(jwtUtil.extractEmail("valid-access-token")).thenReturn(user.getEmail());
        when(userDetailsService.loadUserByUsername(user.getEmail()))
                .thenReturn(new CustomUserDetails(user));
    }

    @Test
    void authenticatesConnectAndAllowsOnlyPrivateOrderQueue() {
        StompHeaderAccessor connect = StompHeaderAccessor.create(StompCommand.CONNECT);
        connect.addNativeHeader("Authorization", "Bearer valid-access-token");
        Message<?> connectMessage = MessageBuilder.createMessage(
                new byte[0], connect.getMessageHeaders());

        Message<?> authenticatedMessage = interceptor.preSend(connectMessage, mock(MessageChannel.class));
        var authentication = StompHeaderAccessor.wrap(authenticatedMessage).getUser();

        StompHeaderAccessor subscribe = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subscribe.setUser(authentication);
        subscribe.setDestination("/user/queue/orders");
        assertDoesNotThrow(() -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subscribe.getMessageHeaders()),
                mock(MessageChannel.class)));

        StompHeaderAccessor deniedSubscribe = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        deniedSubscribe.setUser(authentication);
        deniedSubscribe.setDestination("/topic/all-orders");
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], deniedSubscribe.getMessageHeaders()),
                mock(MessageChannel.class)));
    }

    @Test
    void rejectsConnectWithoutBearerToken() {
        StompHeaderAccessor connect = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<?> message = MessageBuilder.createMessage(new byte[0], connect.getMessageHeaders());

        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(
                message, mock(MessageChannel.class)));
    }
}
