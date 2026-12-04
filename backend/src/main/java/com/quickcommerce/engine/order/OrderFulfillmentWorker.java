package com.quickcommerce.engine.order;

import com.quickcommerce.engine.inventory.DarkStoreInventoryRepository;
import com.quickcommerce.engine.inventory.model.InventoryItem;
import com.quickcommerce.engine.order.model.CustomerOrder;
import com.quickcommerce.engine.order.model.OrderStatus;
import com.quickcommerce.engine.order.model.PaymentStatus;
import com.quickcommerce.engine.order.repository.CustomerOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OrderFulfillmentWorker {

    private final CustomerOrderRepository orderRepository;
    private final DarkStoreInventoryRepository inventoryRepository;

    @Scheduled(fixedDelayString = "${fulfillment.worker-delay-ms:5000}")
    @Transactional
    public void advancePaidOrders() {
        Instant cutoff = Instant.now().minusSeconds(5);
        List<CustomerOrder> orders = orderRepository.findOrdersForFulfillment(
                List.of(OrderStatus.PLACED, OrderStatus.PACKING, OrderStatus.PACKED, OrderStatus.OUT_FOR_DELIVERY),
                PaymentStatus.SUCCESS,
                cutoff);

        for (CustomerOrder order : orders) {
            switch (order.getStatus()) {
                case PLACED -> order.setStatus(OrderStatus.PACKING);
                case PACKING -> order.setStatus(OrderStatus.PACKED);
                case PACKED -> order.setStatus(OrderStatus.OUT_FOR_DELIVERY);
                case OUT_FOR_DELIVERY -> {
                    consumeReservedStock(order);
                    order.setStatus(OrderStatus.DELIVERED);
                }
                default -> {
                    continue;
                }
            }
            order.setStatusUpdatedAt(Instant.now());
        }
    }

    private void consumeReservedStock(CustomerOrder order) {
        for (var item : order.getItems()) {
            InventoryItem inventory = inventoryRepository
                    .findLockedByDarkStoreIdAndProductId(order.getDarkStore().getId(), item.getProduct().getId())
                    .orElseThrow(() -> new IllegalStateException("Reserved inventory item disappeared"));
            inventory.setReservedQuantity(inventory.getReservedQuantity() - item.getQuantity());
            inventory.setOnHandQuantity(inventory.getOnHandQuantity() - item.getQuantity());
        }
    }
}
