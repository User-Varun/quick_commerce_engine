package com.quickcommerce.engine.order;

import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.common.enums.Role;
import com.quickcommerce.engine.common.enums.Status;
import com.quickcommerce.engine.common.exceptions.InvalidArgumentException;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CustomerAddressRepository;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.darkstore.model.Product;
import com.quickcommerce.engine.darkstore.repository.DarkStoreRepository;
import com.quickcommerce.engine.darkstore.repository.ProductRepository;
import com.quickcommerce.engine.order.model.Order;
import com.quickcommerce.engine.order.model.OrderItem;
import com.quickcommerce.engine.user.model.User;
import com.quickcommerce.engine.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Transactional
class OrderFulfillmentServiceTest {

    @Autowired private OrderFulfillmentService fulfillmentService;
    @Autowired private OrderRepository orderRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private CustomerAddressRepository addressRepository;
    @Autowired private DarkStoreRepository darkStoreRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;

    @Test
    void advancesOrderThroughFulfillmentAndConsumesReservationOnDelivery() {
        Fixture fixture = createPlacedOrder();
        Instant due = Instant.now().plusSeconds(1200);

        assertEquals(1, fulfillmentService.advanceDueOrders(due));
        assertEquals(Status.PACKING, fixture.order().getStatus());
        assertEquals(1, fulfillmentService.advanceDueOrders(due.plusSeconds(60)));
        assertEquals(Status.PACKED, fixture.order().getStatus());
        assertEquals(1, fulfillmentService.advanceDueOrders(due.plusSeconds(120)));
        assertEquals(Status.OUT_FOR_DELIVERY, fixture.order().getStatus());
        assertEquals(1, fulfillmentService.advanceDueOrders(due.plusSeconds(180)));

        assertEquals(Status.DELIVERED, fixture.order().getStatus());
        assertEquals(0, fixture.product().getReservedQuantity());
        assertEquals(8, fixture.product().getOnHandQuantity());
        assertEquals(0, fulfillmentService.advanceDueOrders(due.plusSeconds(240)));
    }

    @Test
    void cancellingPlacedOrderRestoresStockAndRejectsLateCancellation() {
        Fixture fixture = createPlacedOrder();
        CustomUserDetails user = new CustomUserDetails(fixture.user());

        var update = fulfillmentService.cancelOrder(user, fixture.order().getId());
        assertEquals(Status.CANCELLED, update.status());
        assertEquals(0, fixture.product().getReservedQuantity());
        assertEquals(10, fixture.product().getOnHandQuantity());

        Fixture packingOrder = createPlacedOrder();
        fulfillmentService.advanceDueOrders(Instant.now().plusSeconds(1200));
        assertEquals(Status.PACKING, packingOrder.order().getStatus());
        assertThrows(
                InvalidArgumentException.class,
                () -> fulfillmentService.cancelOrder(
                        new CustomUserDetails(packingOrder.user()),
                        packingOrder.order().getId()));
    }

    @Test
    void simulatedCancellationRestoresStockAndStopsProgression() {
        Fixture fixture = createPlacedOrder();
        fixture.order().setSimulationCancellation(true);

        assertEquals(1, fulfillmentService.advanceDueOrders(Instant.now().plusSeconds(1200)));

        assertEquals(Status.CANCELLED, fixture.order().getStatus());
        assertEquals(0, fixture.product().getReservedQuantity());
        assertEquals(10, fixture.product().getOnHandQuantity());
        assertEquals(0, fulfillmentService.advanceDueOrders(Instant.now().plusSeconds(2400)));
    }

    private Fixture createPlacedOrder() {
        User user = new User();
        user.setUsername("Fulfillment test customer");
        user.setEmail("fulfillment-" + System.nanoTime() + "@example.test");
        user.setPassword_hash("test-hash");
        user.setRole(Role.CUSTOMER);
        user.setActive(true);
        userRepository.saveAndFlush(user);

        CustomerProfile customer = new CustomerProfile();
        customer.setUser(user);
        customer.setAddresses(new ArrayList<>());
        customer = customerRepository.saveAndFlush(customer);
        user.setRoleId(customer.getId());
        userRepository.saveAndFlush(user);

        CustomerAddress address = new CustomerAddress();
        address.setCustomer(customer);
        address.setLatitude(1.0);
        address.setLongitude(2.0);
        address.setIsDefault(true);
        address = addressRepository.saveAndFlush(address);

        DarkStore store = new DarkStore();
        store.setName("Fulfillment test store");
        store.setLatitude(BigDecimal.ONE);
        store.setLongitude(BigDecimal.ONE);
        store.setDeliveryRadiusMeters(5000);
        store.setActive(true);
        store = darkStoreRepository.saveAndFlush(store);

        Product product = new Product();
        product.setDarkStore(store);
        product.setName("Fulfillment test product");
        product.setOnHandQuantity(8);
        product.setReservedQuantity(2);
        product.setPrice(10);
        product.setActive(true);
        product = productRepository.saveAndFlush(product);

        Order order = new Order();
        order.setCustomer(customer);
        order.setDarkstore(store);
        order.setAddress(address);
        order.setStatus(Status.PLACED);
        order.setTotalAmount(20);
        order.setCreatedAt(Instant.now());
        order.setNextStatusAt(Instant.now().plusSeconds(600));

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setProductName(product.getName());
        item.setQuantity(2);
        item.setUnitPrice(10);
        order.setOrderItems(new ArrayList<>(java.util.List.of(item)));
        order = orderRepository.saveAndFlush(order);

        return new Fixture(order, product, user);
    }

    private record Fixture(Order order, Product product, User user) {
    }
}
