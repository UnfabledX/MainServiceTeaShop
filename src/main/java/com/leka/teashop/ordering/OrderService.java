package com.leka.teashop.ordering;

import com.leka.teashop.catalog.Product;
import com.leka.teashop.catalog.ProductService;
import com.leka.teashop.catalog.ProductStatus;
import com.leka.teashop.common.NotFoundException;
import com.leka.teashop.common.PageContext;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "orderStatus", "userId", "id");

    private final OrderRepository orderRepository;
    private final ProductService productService;
    private final ApplicationEventPublisher publisher;

    /**
     * Creates an order from the cart contents, copying the current product prices.
     *
     * @throws ProductUnavailableException if a product no longer exists or was taken off sale
     */
    @Transactional
    public Long placeOrder(Long userId, Map<Long, Integer> productIdAndCount) {
        if (productIdAndCount.isEmpty()) {
            throw new IllegalStateException("Cannot place an empty order");
        }
        Map<Long, Product> products = productService.findAllById(productIdAndCount.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Order order = new Order(userId, OrderStatus.IN_PROGRESS);
        productIdAndCount.forEach((productId, quantity) -> {
            Product product = products.get(productId);
            if (product == null || product.getStatus() != ProductStatus.PRESENT) {
                throw new ProductUnavailableException(productId);
            }
            order.addItem(new OrderItem(productId, quantity, product.getPriceUA(), product.getPriceEU()));
        });
        orderRepository.save(order);
        publisher.publishEvent(new OrderPlacedEvent(order.getId()));
        return order.getId();
    }

    public OrderDto getOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .map(OrderDto::of)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " is not found"));
    }

    public Page<OrderDto> getOrdersOfUser(Long userId, PageContext context) {
        return orderRepository.findByUserId(userId, page(context)).map(OrderDto::of);
    }

    public Page<OrderDto> getOrdersByStatus(OrderStatus status, PageContext context) {
        return orderRepository.findByOrderStatus(status, page(context)).map(OrderDto::of);
    }

    public Page<OrderDto> getAllOrders(PageContext context) {
        return orderRepository.findAll(page(context)).map(OrderDto::of);
    }

    public long countByStatus(OrderStatus status) {
        return orderRepository.countByOrderStatus(status);
    }

    @Transactional
    public void updateStatus(Long orderId, OrderStatus status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order " + orderId + " is not found"));
        order.setOrderStatus(status);
    }

    private static Pageable page(PageContext context) {
        String field = SORTABLE_FIELDS.contains(context.getSortField()) ? context.getSortField() : "createdAt";
        Sort sort = Sort.Direction.DESC.name().equalsIgnoreCase(context.getSortDirection())
                ? Sort.by(field).descending() : Sort.by(field).ascending();
        return PageRequest.of(Math.max(context.getPageNo() - 1, 0), Math.min(context.getPageSize(), 100), sort);
    }
}
