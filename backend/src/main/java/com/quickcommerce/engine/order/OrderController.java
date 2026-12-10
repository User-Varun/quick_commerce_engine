package com.quickcommerce.engine.order;

import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.order.dto.PlaceOrderRequestDTO;
import com.quickcommerce.engine.order.dto.OrderStatusUpdateDTO;
import com.quickcommerce.engine.order.dto.PlacedOrderResponseDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PutMapping
    public ResponseEntity<PlacedOrderResponseDTO> placeOrder(
            @AuthenticationPrincipal CustomUserDetails user ,
            @Valid @RequestBody PlaceOrderRequestDTO request){
        return ResponseEntity.ok().body(orderService.placeOrder(user , request));
    }

    @GetMapping
    public ResponseEntity<List<PlacedOrderResponseDTO>> getOrders(
            @AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(orderService.getOrders(user));
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<OrderStatusUpdateDTO> cancelOrder(
            @PathVariable long orderId,
            @AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(orderService.cancelOrder(user, orderId));
    }
}
