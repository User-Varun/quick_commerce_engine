package com.quickcommerce.engine.order;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class OrderFulfillmentSimulator {

    private final OrderFulfillmentService orderFulfillmentService;

    @Scheduled(fixedDelayString = "${orders.simulation.poll-interval-ms:1000}")
    public void advanceDueOrders() {
        orderFulfillmentService.advanceDueOrders(Instant.now());
    }
}
