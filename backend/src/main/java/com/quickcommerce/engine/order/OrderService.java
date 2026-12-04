package com.quickcommerce.engine.order;

import com.quickcommerce.engine.common.exceptions.*;
import com.quickcommerce.engine.customer.model.CartItem;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerCart;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CustomerCartRepository;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.darkstore.DarkStoreService;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.inventory.DarkStoreInventoryRepository;
import com.quickcommerce.engine.inventory.model.InventoryItem;
import com.quickcommerce.engine.order.dto.MockPaymentRequest;
import com.quickcommerce.engine.order.dto.OrderResponse;
import com.quickcommerce.engine.order.model.CustomerOrder;
import com.quickcommerce.engine.order.model.OrderItem;
import com.quickcommerce.engine.order.model.OrderStatus;
import com.quickcommerce.engine.order.model.PaymentStatus;
import com.quickcommerce.engine.order.repository.CustomerOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final CustomerRepository customerRepository;
    private final CustomerCartRepository cartRepository;
    private final DarkStoreService darkStoreService;
    private final DarkStoreInventoryRepository inventoryRepository;
    private final CustomerOrderRepository orderRepository;

    @Transactional
    public OrderResponse placeOrder(long userId, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key header is required and must be at most 100 characters");
        }

        CustomerProfile customer = customerRepository.findLockedByUserId(userId)
                .orElseThrow(() -> new CustomerNotFoundException("userId: " + userId));

        var existingOrder = orderRepository.findByCustomerIdAndIdempotencyKey(
                customer.getId(), idempotencyKey);
        if (existingOrder.isPresent()) {
            return OrderResponse.from(existingOrder.get());
        }

        CustomerCart cart = cartRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new CartNotFoundException(String.valueOf(customer.getId())));
        if (cart.getItems().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot place an order with an empty cart");
        }

        CustomerAddress address = customer.getAddresses().stream()
                .filter(candidate -> Boolean.TRUE.equals(candidate.getIsDefault()))
                .findFirst()
                .orElseThrow(() -> new CustomerAddressNotFoundException("No default address found"));
        DarkStore store = darkStoreService.getNearestStore(address.getLatitude(), address.getLongitude())
                .orElseThrow(() -> new DarkstoreNotFoundException("No store delivers to the default address"));

        CustomerOrder order = new CustomerOrder();
        order.setCustomer(customer);
        order.setDarkStore(store);
        order.setIdempotencyKey(idempotencyKey);
        order.setStatus(OrderStatus.PLACED);
        order.setPaymentStatus(PaymentStatus.PENDING);

        BigDecimal total = BigDecimal.ZERO;
        List<InventoryItem> reservedItems = new ArrayList<>();
        for (CartItem cartItem : cart.getItems()) {
            InventoryItem inventory = inventoryRepository
                    .findLockedByDarkStoreIdAndProductId(store.getId(), cartItem.getProduct().getId())
                    .orElseThrow(() -> new OutOfStockException(
                            cartItem.getProduct().getName() + " is not available at the selected store"));

            int available = inventory.getOnHandQuantity() - inventory.getReservedQuantity();
            if (available < cartItem.getQuantity()) {
                throw new OutOfStockException(cartItem.getProduct().getName() + " is out of stock");
            }

            inventory.setReservedQuantity(inventory.getReservedQuantity() + cartItem.getQuantity());
            reservedItems.add(inventory);

            BigDecimal price = BigDecimal.valueOf(cartItem.getProduct().getPrice());
            total = total.add(price.multiply(BigDecimal.valueOf(cartItem.getQuantity())));

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(cartItem.getProduct());
            orderItem.setProductName(cartItem.getProduct().getName());
            orderItem.setUnitPrice(price);
            orderItem.setQuantity(cartItem.getQuantity());
            order.getItems().add(orderItem);
        }

        order.setTotalAmount(total);
        order.setCreatedAt(Instant.now());
        order.setStatusUpdatedAt(order.getCreatedAt());
        CustomerOrder savedOrder = orderRepository.saveAndFlush(order);
        inventoryRepository.saveAll(reservedItems);
        cart.getItems().clear();
        return OrderResponse.from(savedOrder);
    }

    @Transactional
    public OrderResponse processMockPayment(long customerId, long orderId, MockPaymentRequest payment) {
        CustomerOrder order = orderRepository.findLockedById(orderId)
                .filter(candidate -> candidate.getCustomer().getId().equals(customerId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        if (order.getPaymentStatus() != PaymentStatus.PENDING) {
            return OrderResponse.from(order);
        }

        order.setPaymentStatus(payment.success() ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);
        if (!payment.success()) {
            order.setStatus(OrderStatus.CANCELLED);
            order.setStatusUpdatedAt(Instant.now());
            releaseReservation(order);
        }
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrderHistory(long customerId) {
        return orderRepository.findAllByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(long customerId, long orderId) {
        CustomerOrder order = orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        return OrderResponse.from(order);
    }

    private void releaseReservation(CustomerOrder order) {
        for (OrderItem item : order.getItems()) {
            InventoryItem inventory = inventoryRepository
                    .findLockedByDarkStoreIdAndProductId(order.getDarkStore().getId(), item.getProduct().getId())
                    .orElseThrow(() -> new InventoryItemNotFoundException(item.getProduct().getName()));
            inventory.setReservedQuantity(inventory.getReservedQuantity() - item.getQuantity());
        }
    }
}
