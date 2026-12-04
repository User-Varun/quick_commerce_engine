package com.quickcommerce.engine.order;

import com.quickcommerce.engine.common.exceptions.OutOfStockException;
import com.quickcommerce.engine.customer.model.CartItem;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerCart;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CartItemRepository;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.darkstore.DarkStoreRepository;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.inventory.DarkStoreInventoryRepository;
import com.quickcommerce.engine.inventory.model.InventoryItem;
import com.quickcommerce.engine.order.dto.MockPaymentRequest;
import com.quickcommerce.engine.order.model.OrderStatus;
import com.quickcommerce.engine.order.model.PaymentStatus;
import com.quickcommerce.engine.order.repository.CustomerOrderRepository;
import com.quickcommerce.engine.product.ProductRepository;
import com.quickcommerce.engine.product.model.Product;
import com.quickcommerce.engine.user.enums.Role;
import com.quickcommerce.engine.user.model.User;
import com.quickcommerce.engine.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class OrderConcurrencyTest {

    private static final AtomicInteger STORE_COORDINATE = new AtomicInteger(0);

    @Autowired private OrderService orderService;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private DarkStoreRepository darkStoreRepository;
    @Autowired private DarkStoreInventoryRepository inventoryRepository;
    @Autowired private CustomerOrderRepository orderRepository;

    @Test
    void simultaneousOrdersCannotOversellSharedInventory() throws Exception {
        Product product = createProduct();
        DarkStore store = createStore();
        double coordinate = store.getLatitude().doubleValue();
        CustomerProfile first = createCustomer(product, 2, coordinate);
        CustomerProfile second = createCustomer(product, 2, coordinate);
        InventoryItem inventory = createInventory(store, product, 3);

        var executor = Executors.newFixedThreadPool(2);
        try {
            var firstOrder = CompletableFuture.supplyAsync(
                    () -> tryPlace(first.getUser().getId(), "checkout-" + UUID.randomUUID()), executor);
            var secondOrder = CompletableFuture.supplyAsync(
                    () -> tryPlace(second.getUser().getId(), "checkout-" + UUID.randomUUID()), executor);

            int successfulOrders = (firstOrder.get() ? 1 : 0) + (secondOrder.get() ? 1 : 0);
            assertEquals(1, successfulOrders);
        } finally {
            executor.shutdownNow();
        }

        InventoryItem updated = inventoryRepository.findById(inventory.getId()).orElseThrow();
        assertEquals(2, updated.getReservedQuantity());
        assertEquals(1, updated.getOnHandQuantity() - updated.getReservedQuantity());
    }

    @Test
    void concurrentDuplicateCheckoutReturnsTheSameOrder() throws Exception {
        Product product = createProduct();
        DarkStore store = createStore();
        CustomerProfile customer = createCustomer(product, 1, store.getLatitude().doubleValue());
        InventoryItem inventory = createInventory(store, product, 5);
        String idempotencyKey = "checkout-" + UUID.randomUUID();

        var executor = Executors.newFixedThreadPool(2);
        try {
            var firstOrder = CompletableFuture.supplyAsync(
                    () -> orderService.placeOrder(customer.getUser().getId(), idempotencyKey), executor);
            var retry = CompletableFuture.supplyAsync(
                    () -> orderService.placeOrder(customer.getUser().getId(), idempotencyKey), executor);

            assertEquals(firstOrder.get().id(), retry.get().id());
        } finally {
            executor.shutdownNow();
        }

        InventoryItem updated = inventoryRepository.findById(inventory.getId()).orElseThrow();
        assertEquals(1, updated.getReservedQuantity());
        assertEquals(1, orderRepository.findAllByCustomerIdOrderByCreatedAtDesc(customer.getId()).size());
    }

    @Test
    void failedMockPaymentReleasesTheReservation() {
        Product product = createProduct();
        DarkStore store = createStore();
        CustomerProfile customer = createCustomer(product, 2, store.getLatitude().doubleValue());
        InventoryItem inventory = createInventory(store, product, 5);

        var placed = orderService.placeOrder(customer.getUser().getId(), "checkout-" + UUID.randomUUID());
        var failed = orderService.processMockPayment(
                customer.getId(), placed.id(), new MockPaymentRequest(false));

        assertEquals(PaymentStatus.FAILED, failed.paymentStatus());
        assertEquals(OrderStatus.CANCELLED, failed.status());
        InventoryItem updated = inventoryRepository.findById(inventory.getId()).orElseThrow();
        assertEquals(0, updated.getReservedQuantity());
        assertEquals(5, updated.getOnHandQuantity());
    }

    private boolean tryPlace(long userId, String idempotencyKey) {
        try {
            orderService.placeOrder(userId, idempotencyKey);
            return true;
        } catch (OutOfStockException expected) {
            return false;
        }
    }

    private Product createProduct() {
        Product product = new Product();
        product.setName("Test product " + UUID.randomUUID());
        product.setCategory("Test");
        product.setPrice(10.0);
        product.setActive(true);
        return productRepository.saveAndFlush(product);
    }

    private DarkStore createStore() {
        int coordinate = STORE_COORDINATE.getAndAdd(20);
        DarkStore store = new DarkStore();
        store.setName("Test store " + UUID.randomUUID());
        store.setLatitude(BigDecimal.valueOf(coordinate));
        store.setLongitude(BigDecimal.ZERO);
        store.setDeliveryRadiusMeters(5000);
        store.setActive(true);
        return darkStoreRepository.saveAndFlush(store);
    }

    private CustomerProfile createCustomer(Product product, int quantity, double coordinate) {
        User user = new User();
        user.setUsername("Test customer");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPassword_hash("test-hash");
        user.setRole(Role.CUSTOMER);
        user.setActive(true);
        userRepository.saveAndFlush(user);

        CustomerProfile customer = new CustomerProfile();
        customer.setUser(user);
        CustomerCart cart = new CustomerCart();
        cart.setCustomer(customer);
        customer.setCart(cart);

        CustomerAddress address = new CustomerAddress();
        address.setCustomer(customer);
        address.setLatitude(coordinate);
        address.setLongitude(0);
        address.setIsDefault(true);
        customer.getAddresses().add(address);
        customerRepository.saveAndFlush(customer);

        CartItem cartItem = new CartItem();
        cartItem.setCart(customer.getCart());
        cartItem.setProduct(product);
        cartItem.setQuantity(quantity);
        cartItemRepository.saveAndFlush(cartItem);
        return customer;
    }

    private InventoryItem createInventory(DarkStore store, Product product, int quantity) {
        InventoryItem inventory = new InventoryItem();
        inventory.setDarkStore(store);
        inventory.setProduct(product);
        inventory.setOnHandQuantity(quantity);
        inventory.setReservedQuantity(0);
        return inventoryRepository.saveAndFlush(inventory);
    }
}
