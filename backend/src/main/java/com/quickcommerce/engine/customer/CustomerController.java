package com.quickcommerce.engine.customer;

import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.customer.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/customer")
public class CustomerController {

    private  final CustomerService customerService;

    /**
     * Methods
     * 1. show the customer the products from the nearest store ( populate the home page )
     * 2. manage add to cart
     * 3. handle order placed
     * 4. track order using events ( web-sockets )
     * 5. search products ( fast search )
     */

    @PostMapping("/add-to-cart")
    public ResponseEntity<String> addToCart(@Valid @RequestBody AddToCartRequest req, @AuthenticationPrincipal CustomUserDetails userDetails){
        customerService.addProductToCart(userDetails.getId() , req);
        return ResponseEntity.ok().body("product added to cart successfully");
    }

    @PostMapping("/add-address")
    public ResponseEntity<String> addAddress(
            @Valid @RequestBody AddCustomerAddresssRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails){

        String res = customerService.addAddress(userDetails.getId(), request);

       return ResponseEntity.ok().body(res);
    }

    @PutMapping("/addresses/{addressId}/default")
    public ResponseEntity<Void> setDefaultAddress(
            @PathVariable long addressId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        customerService.setDefaultAddress(userDetails.getRoleId(), addressId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/addresses/{addressId}")
    public ResponseEntity<Void> deleteAddress(
            @PathVariable long addressId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        customerService.deleteAddress(userDetails.getId(), addressId);
        return ResponseEntity.noContent().build();
    }

    /**
     * show customer all the products available at the nearest darkstore
     * @return
     */
    @GetMapping("/products")
    public ResponseEntity<List<GetProductsResponse>> getProducts(@AuthenticationPrincipal CustomUserDetails userDetails){
        return ResponseEntity.ok(customerService.getProducts(userDetails.getRoleId()));
    }

    @GetMapping("/profile")
    public ResponseEntity<CustomerProfileResponse> getCustomerProfile(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(customerService.getCustomerProfile(userDetails.getRoleId()));
    }

    @GetMapping("/cart")
    public ResponseEntity<List<CartItemDto>> getCustomerCartProducts(@AuthenticationPrincipal CustomUserDetails userDetails){
        return ResponseEntity.ok(customerService.getCustomerCartProducts(userDetails.getRoleId()));
    }

    @PutMapping("/cart/{productId}")
    public ResponseEntity<Void> setCartQuantity(
            @PathVariable long productId,
            @Valid @RequestBody UpdateCartItemRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        customerService.setCartQuantity(userDetails.getRoleId(), productId, request.quantity());
        return ResponseEntity.noContent().build();
    }
}
