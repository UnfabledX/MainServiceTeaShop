package com.leka.teashop.ordering;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Template helper ({@code @orderUtil}) for the admin header badge.
 */
@Component("orderUtil")
@RequiredArgsConstructor
public class OrderUtil {

    private final OrderService orderService;

    public String countAllOrdersInProcess() {
        return String.valueOf(orderService.countByStatus(OrderStatus.IN_PROGRESS));
    }
}
