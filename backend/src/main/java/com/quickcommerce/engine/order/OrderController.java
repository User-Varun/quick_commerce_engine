package com.quickcommerce.engine.order;

import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.order.dto.MockPaymentRequest;
import com.quickcommerce.engine.order.dto.OrderResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/customer/orders")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(
            @AuthenticationPrincipal CustomUserDetails user,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.placeOrder(user.getId(), idempotencyKey));
    }

    @PostMapping("/{orderId}/payment")
    public OrderResponse pay(
            @AuthenticationPrincipal CustomUserDetails user,
            @PathVariable long orderId,
            @RequestBody MockPaymentRequest request) {
        return orderService.processMockPayment(user.getRoleId(), orderId, request);
    }

    @GetMapping
    public List<OrderResponse> history(@AuthenticationPrincipal CustomUserDetails user) {
        return orderService.getOrderHistory(user.getRoleId());
    }

    @GetMapping("/{orderId}")
    public OrderResponse getOrder(
            @AuthenticationPrincipal CustomUserDetails user,
            @PathVariable long orderId) {
        return orderService.getOrder(user.getRoleId(), orderId);
    }
}
