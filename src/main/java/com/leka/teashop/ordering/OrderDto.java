package com.leka.teashop.ordering;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderDto {
    private Long id;
    private Long userId;
    private LocalDateTime createdAt;
    private OrderStatus orderStatus;
    private List<Item> items;

    /**
     * Product id to quantity, in order of the items (used by the views).
     */
    public Map<Long, Integer> getProductIdAndCount() {
        Map<Long, Integer> result = new LinkedHashMap<>();
        items.forEach(item -> result.put(item.productId(), item.quantity()));
        return result;
    }

    public record Item(Long productId, int quantity, BigDecimal priceUA, BigDecimal priceEU) {
    }

    static OrderDto of(Order order) {
        return OrderDto.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .createdAt(order.getCreatedAt())
                .orderStatus(order.getOrderStatus())
                .items(order.getItems().stream()
                        .map(i -> new Item(i.getProductId(), i.getQuantity(), i.getPriceUA(), i.getPriceEU()))
                        .toList())
                .build();
    }
}
