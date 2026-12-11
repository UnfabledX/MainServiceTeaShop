package com.leka.teashop.ordering;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The shopping cart of the current session: product id to quantity.
 * Nothing is written to the database until the user checks out.
 * Available in templates as {@code @cart}.
 */
@Component("cart")
@SessionScope
public class Cart implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
    public static final int MAX_QUANTITY = 99;

    private final Map<Long, Integer> items = new LinkedHashMap<>();

    public synchronized void add(Long productId, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        items.merge(productId, quantity, (a, b) -> Math.min(a + b, MAX_QUANTITY));
    }

    public synchronized void increase(Long productId) {
        items.computeIfPresent(productId, (id, count) -> Math.min(count + 1, MAX_QUANTITY));
    }

    public synchronized void decrease(Long productId) {
        items.computeIfPresent(productId, (id, count) -> count > 1 ? count - 1 : null);
    }

    public synchronized void remove(Long productId) {
        items.remove(productId);
    }

    public synchronized void clear() {
        items.clear();
    }

    public synchronized boolean isEmpty() {
        return items.isEmpty();
    }

    /**
     * Number of distinct products in the cart.
     */
    public synchronized int size() {
        return items.size();
    }

    /**
     * Number of items in the cart, counting each product as many times as it is ordered.
     */
    public synchronized int totalQuantity() {
        return items.values().stream().mapToInt(Integer::intValue).sum();
    }

    public synchronized int quantityOf(Long productId) {
        return items.getOrDefault(productId, 0);
    }

    public synchronized Map<Long, Integer> getProductIdAndCount() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(items));
    }
}
