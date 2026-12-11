package com.leka.teashop.ordering;

import com.leka.teashop.catalog.Product;
import com.leka.teashop.catalog.ProductDto;
import com.leka.teashop.catalog.ProductMapper;
import com.leka.teashop.catalog.ProductService;
import com.leka.teashop.catalog.ProductViews;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Builds the product lists the order and cart pages (and emails) render.
 * Products are loaded with one query per page instead of one per line.
 */
@Component
@RequiredArgsConstructor
public class OrderViews {

    private static final DateTimeFormatter ORDER_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");

    private final ProductService productService;
    private final ProductMapper productMapper;
    private final ProductViews productViews;

    /**
     * Products in the cart, with their current prices.
     */
    public List<ProductDto> productsInCart(Map<Long, Integer> productIdAndCount) {
        Map<Long, Product> products = load(productIdAndCount.keySet());
        return productIdAndCount.keySet().stream()
                .map(products::get)
                .filter(product -> product != null)
                .map(productMapper::toDto)
                .toList();
    }

    /**
     * The cart with prices and sums in the visitor's currency. Products that no longer exist are left out.
     */
    public CartView cartView(Map<Long, Integer> productIdAndCount) {
        List<CartView.Line> lines = new ArrayList<>();
        BigDecimal totalUA = BigDecimal.ZERO;
        BigDecimal totalEU = BigDecimal.ZERO;
        int count = 0;
        for (ProductDto product : productsInCart(productIdAndCount)) {
            int quantity = productIdAndCount.get(product.getId());
            BigDecimal sumUA = product.getPriceUA().multiply(BigDecimal.valueOf(quantity));
            BigDecimal sumEU = product.getPriceEU().multiply(BigDecimal.valueOf(quantity));
            totalUA = totalUA.add(sumUA);
            totalEU = totalEU.add(sumEU);
            count += quantity;
            lines.add(new CartView.Line(productViews.of(product), quantity, ProductViews.money(sumUA, sumEU)));
        }
        return new CartView(lines, count, ProductViews.money(totalUA, totalEU));
    }

    /**
     * For each order, its products with the prices paid at checkout.
     */
    public List<List<ProductDto>> productsPerOrder(List<OrderDto> orders) {
        Set<Long> ids = orders.stream()
                .flatMap(order -> order.getItems().stream())
                .map(OrderDto.Item::productId)
                .collect(Collectors.toSet());
        Map<Long, Product> products = load(ids);
        return orders.stream()
                .map(order -> order.getItems().stream()
                        .map(item -> withOrderPrices(products.get(item.productId()), item))
                        .toList())
                .toList();
    }

    /**
     * Orders with product names in the visitor's language and sums at the prices paid at checkout.
     */
    public List<OrderView> orderViews(List<OrderDto> orders) {
        Map<Long, Product> products = load(orders.stream()
                .flatMap(order -> order.getItems().stream())
                .map(OrderDto.Item::productId)
                .collect(Collectors.toSet()));
        return orders.stream().map(order -> orderView(order, products)).toList();
    }

    private OrderView orderView(OrderDto order, Map<Long, Product> products) {
        List<OrderView.Line> lines = new ArrayList<>();
        BigDecimal totalUA = BigDecimal.ZERO;
        BigDecimal totalEU = BigDecimal.ZERO;
        int count = 0;
        for (OrderDto.Item item : order.getItems()) {
            BigDecimal quantity = BigDecimal.valueOf(item.quantity());
            BigDecimal sumUA = item.priceUA().multiply(quantity);
            BigDecimal sumEU = item.priceEU().multiply(quantity);
            totalUA = totalUA.add(sumUA);
            totalEU = totalEU.add(sumEU);
            count += item.quantity();
            Product product = products.get(item.productId());
            String name = product == null ? null : productViews.of(productMapper.toDto(product)).name();
            lines.add(new OrderView.Line(item.productId(), name, item.quantity(), ProductViews.money(sumUA, sumEU)));
        }
        String date = order.getCreatedAt() == null ? "" : ORDER_DATE.format(order.getCreatedAt());
        return new OrderView(order.getId(), order.getUserId(), date, order.getOrderStatus(), lines, count,
                ProductViews.money(totalUA, totalEU));
    }

    public List<ProductDto> productsOf(OrderDto order) {
        return productsPerOrder(List.of(order)).get(0);
    }

    public List<Map<Long, Integer>> productIdAndCountPerOrder(List<OrderDto> orders) {
        return orders.stream().map(OrderDto::getProductIdAndCount).toList();
    }

    private ProductDto withOrderPrices(Product product, OrderDto.Item item) {
        ProductDto dto = productMapper.toDto(product);
        dto.setPriceUA(item.priceUA());
        dto.setPriceEU(item.priceEU());
        return dto;
    }

    private Map<Long, Product> load(Collection<Long> ids) {
        return productService.findAllById(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
    }
}
