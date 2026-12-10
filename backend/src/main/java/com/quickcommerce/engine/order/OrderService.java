package com.quickcommerce.engine.order;

import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.common.enums.Status;
import com.quickcommerce.engine.common.exceptions.*;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.customer.repository.CustomerAddressRepository;
import com.quickcommerce.engine.customer.repository.CustomerRepository;
import com.quickcommerce.engine.customer.repository.CustomerCartRepository;
import com.quickcommerce.engine.customer.repository.CartItemRepository;
import com.quickcommerce.engine.darkstore.model.Product;
import com.quickcommerce.engine.darkstore.repository.DarkStoreRepository;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.darkstore.repository.ProductRepository;
import com.quickcommerce.engine.order.dto.OrderItemDTO;
import com.quickcommerce.engine.order.dto.OrderStatusUpdateDTO;
import com.quickcommerce.engine.order.dto.PlaceOrderRequestDTO;
import com.quickcommerce.engine.order.dto.PlacedOrderResponseDTO;
import com.quickcommerce.engine.order.event.OrderStatusChangedEvent;
import com.quickcommerce.engine.order.model.Order;
import com.quickcommerce.engine.order.model.OrderItem;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final CustomerRepository customerRepository;
    private final DarkStoreRepository darkStoreRepository;
    private final CustomerAddressRepository customerAddressRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final CustomerCartRepository customerCartRepository;
    private final CartItemRepository cartItemRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final OrderFulfillmentService orderFulfillmentService;

    @Value("${orders.simulation.step-delay-ms:10000}")
    private long stepDelayMs;

    @Value("${orders.simulation.cancellation-rate:0.0}")
    private double simulationCancellationRate;


    @Transactional
    public PlacedOrderResponseDTO placeOrder(CustomUserDetails user, PlaceOrderRequestDTO request) {

        // 1. Validate request items
        if (request.getOrderItems() == null || request.getOrderItems().isEmpty()) {
            throw new InvalidArgumentException("List of items to order is empty or null.");
        }

        CustomerProfile customer = customerRepository.findById(user.getRoleId())
                .orElseThrow(() -> new CustomerNotFoundException("Customer not found: " + user.getRoleId()));

        DarkStore darkStore = darkStoreRepository.findById(request.getDarkStoreId())
                .orElseThrow(() -> new DarkstoreNotFoundException("DarkStore not found: " + request.getDarkStoreId()));

        CustomerAddress address = customerAddressRepository.findById(request.getAddressId())
                .orElseThrow(() -> new CustomerAddressNotFoundException("Address not found: " + request.getAddressId()));

        // Optional security check: ensure address belongs to this customer
        if (!address.getCustomer().getId().equals(customer.getId())) {
            throw new InvalidArgumentException("Address does not belong to the authenticated customer.");
        }

        // 2. Create the Order first so OrderItems can reference it
        Order order = new Order();
        order.setCustomer(customer);
        order.setDarkstore(darkStore);
        order.setAddress(address);
        order.setStatus(Status.PLACED);
        order.setCreatedAt(Instant.now());
        order.setStatusUpdatedAt(order.getCreatedAt());
        order.setNextStatusAt(order.getCreatedAt().plusMillis(stepDelayMs));
        if (simulationCancellationRate < 0 || simulationCancellationRate > 1) {
            throw new IllegalStateException("orders.simulation.cancellation-rate must be between 0 and 1.");
        }
        order.setSimulationCancellation(
                ThreadLocalRandom.current().nextDouble() < simulationCancellationRate);

        // 3. Validate darkstore stock, reserve items, decrease onHandQuantity, and map OrderItems
        List<OrderItem> orderItems = request.getOrderItems()
                .stream()
                .map(item -> {
                    if (item.getQuantity() == null || item.getQuantity() <= 0) {
                        throw new InvalidArgumentException("Quantity must be greater than 0 for product: " + item.getProductId());
                    }

                    // Fetch product ensuring it belongs to THIS darkStore and is active
                    Product product = productRepository
                            .findByDarkStoreIdAndIdAndActiveTrue(darkStore.getId(), item.getProductId())
                            .orElseThrow(() -> new ProductNotFoundException(
                                    "Active product " + item.getProductId() + " not found in darkstore " + darkStore.getId()));

                    // Ensure darkstore has enough quantity to reserve
                    int availableToReserve = product.getOnHandQuantity();
                    if (availableToReserve < item.getQuantity()) throw new InsufficientStockException("Insufficient stock for product: " + product.getName());


                    // Reserve the items & decrease from product's onHandQuantity
                    product.setOnHandQuantity(product.getOnHandQuantity() - item.getQuantity());
                    product.setReservedQuantity(product.getReservedQuantity() + item.getQuantity());
                    // Because of @Transactional, JPA dirty-checking automatically saves product updates on commit

                    OrderItem orderItem = new OrderItem();
                    orderItem.setOrder(order);
                    orderItem.setProduct(product);
                    orderItem.setProductName(product.getName());
                    orderItem.setQuantity(item.getQuantity());
                    orderItem.setUnitPrice(product.getPrice());

                    return orderItem;
                })
                .toList();

        // 4. Calculate totalAmount
        double totalAmount = orderItems.stream()
                .mapToDouble(item -> item.getUnitPrice() * item.getQuantity())
                .sum();

        // 5. Attach items and save order
        order.setOrderItems(orderItems);
        order.setTotalAmount(totalAmount);

        Order savedOrder = orderRepository.save(order);
        eventPublisher.publishEvent(new OrderStatusChangedEvent(
                savedOrder.getCustomer().getUser().getEmail(),
                new OrderStatusUpdateDTO(savedOrder.getId(), savedOrder.getStatus(), savedOrder.getCreatedAt())));

        customerCartRepository.findByCustomerId(customer.getId()).ifPresent(cart -> {
            cartItemRepository.deleteAll(cart.getItems());
            cart.getItems().clear();
        });

        // 6. Map to response DTO
        PlacedOrderResponseDTO response = new PlacedOrderResponseDTO();
        response.setOrderId(savedOrder.getId());
        response.setCustomerId(savedOrder.getCustomer().getId());
        response.setDarkstoreId(savedOrder.getDarkstore().getId());
        response.setAddressId(savedOrder.getAddress().getId());
        response.setStatus(savedOrder.getStatus());
        response.setTotalAmount(savedOrder.getTotalAmount());
        response.setCreatedAt(savedOrder.getCreatedAt());
        response.setStatusUpdatedAt(savedOrder.getStatusUpdatedAt());

        List<OrderItemDTO> itemDTOs = savedOrder.getOrderItems()
                .stream()
                .map(item -> {
                    OrderItemDTO itemDTO = new OrderItemDTO();
                    itemDTO.setProductId(item.getProduct().getId());
                    itemDTO.setProductName(item.getProductName());
                    itemDTO.setQuantity(item.getQuantity());
                    itemDTO.setUnitPrice(item.getUnitPrice());
                    return itemDTO;
                })
                .toList();

        response.setOrderItems(itemDTOs);

        return response;
    }

    @Transactional(readOnly = true)
    public List<PlacedOrderResponseDTO> getOrders(CustomUserDetails user) {

        CustomerProfile customer = customerRepository.findById(user.getRoleId())
                .orElseThrow(() -> new CustomerNotFoundException("Customer not found: " + user.getRoleId()));

        return orderRepository.findByCustomer_IdOrderByCreatedAtDesc(customer.getId())
                .stream()
                .map(order -> {
                    PlacedOrderResponseDTO response = new PlacedOrderResponseDTO();
                    response.setOrderId(order.getId());
                    response.setCustomerId(order.getCustomer().getId());
                    response.setDarkstoreId(order.getDarkstore().getId());
                    response.setAddressId(order.getAddress().getId());
                    response.setStatus(order.getStatus());
                    response.setTotalAmount(order.getTotalAmount());
                    response.setCreatedAt(order.getCreatedAt());
                    response.setStatusUpdatedAt(order.getStatusUpdatedAt());

                    List<OrderItemDTO> itemDTOs = order.getOrderItems()
                            .stream()
                            .map(item -> {
                                OrderItemDTO itemDTO = new OrderItemDTO();
                                itemDTO.setProductId(item.getProduct().getId());
                                itemDTO.setProductName(item.getProductName());
                                itemDTO.setQuantity(item.getQuantity());
                                itemDTO.setUnitPrice(item.getUnitPrice());
                                return itemDTO;
                            })
                            .toList();
                    response.setOrderItems(itemDTOs);
                    return response;
                })
                .toList();
    }

    public OrderStatusUpdateDTO cancelOrder(CustomUserDetails user, long orderId) {
        return orderFulfillmentService.cancelOrder(user, orderId);
    }
}
