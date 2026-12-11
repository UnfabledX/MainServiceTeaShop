package com.leka.teashop.ordering;

import com.leka.teashop.account.AddressOfDeliveryDto;
import com.leka.teashop.account.AddressOfDeliveryMapper;
import com.leka.teashop.account.User;
import com.leka.teashop.account.UserDetailsDto;
import com.leka.teashop.account.UserMapper;
import com.leka.teashop.account.UserService;
import com.leka.teashop.catalog.ProductService;
import com.leka.teashop.catalog.ProductStatus;
import com.leka.teashop.catalog.ProductDto;
import com.leka.teashop.common.PageContext;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Cart and checkout for logged-in users. The cart lives in the session ({@link Cart});
 * an order is written to the database only at checkout.
 */
@Log4j2
@Controller
@RequiredArgsConstructor
public class OrderController {

    private final Cart cart;
    private final OrderService orderService;
    private final OrderViews orderViews;
    private final ProductService productService;
    private final UserService userService;
    private final UserMapper userMapper;
    private final AddressOfDeliveryMapper deliveryMapper;

    /**
     * Adds a product to the cart. An htmx request gets the "added" state of the button back,
     * plus the new number on the cart button; a plain form post goes to the cart.
     */
    @PostMapping("/cart/add")
    public String addToCart(@RequestParam("id") Long productId,
                            @RequestParam(name = "quantity", defaultValue = "1") int quantity,
                            @RequestHeader(name = "HX-Request", required = false) String htmx,
                            Model model) {
        if (productService.findById(productId).getStatus() == ProductStatus.PRESENT) {
            cart.add(productId, Math.min(Math.max(quantity, 1), Cart.MAX_QUANTITY));
        }
        if (htmx != null) {
            model.addAttribute("productId", productId);
            return "fragments/cart :: added";
        }
        return "redirect:/cart";
    }

    @GetMapping("/cart")
    public String getCartPage(Model model, @AuthenticationPrincipal User principal) {
        addCartAttributes(model);
        if (principal != null && !model.containsAttribute("user")) {
            User user = userService.getUser(principal.getId());
            model.addAttribute("user", userMapper.toDto(user));
            model.addAttribute("address", user.getAddressOfDelivery() != null
                    ? deliveryMapper.toDto(user.getAddressOfDelivery()) : new AddressOfDeliveryDto());
        }
        return "cart";
    }

    @PostMapping("/cart/{id}/increase")
    public String increase(@PathVariable("id") Long productId,
                           @RequestHeader(name = "HX-Request", required = false) String htmx, Model model,
                           HttpServletResponse response) {
        cart.increase(productId);
        return cartUpdated(htmx, model, response);
    }

    @PostMapping("/cart/{id}/decrease")
    public String decrease(@PathVariable("id") Long productId,
                           @RequestHeader(name = "HX-Request", required = false) String htmx, Model model,
                           HttpServletResponse response) {
        cart.decrease(productId);
        return cartUpdated(htmx, model, response);
    }

    @PostMapping("/cart/{id}/remove")
    public String remove(@PathVariable("id") Long productId,
                         @RequestHeader(name = "HX-Request", required = false) String htmx, Model model,
                         HttpServletResponse response) {
        cart.remove(productId);
        return cartUpdated(htmx, model, response);
    }

    /**
     * Where "Sign in to order" leads: signing in comes back here, and this goes on to the cart's form.
     */
    @GetMapping("/checkout")
    public String checkoutAfterSignIn() {
        return "redirect:/cart#checkout";
    }

    @PostMapping("/checkout")
    public String checkout(@Valid @ModelAttribute("user") UserDetailsDto userDetailsDto,
                           BindingResult resultUser,
                           @Valid @ModelAttribute("address") AddressOfDeliveryDto deliveryDto,
                           BindingResult resultDelivery,
                           @AuthenticationPrincipal User principal,
                           Model model,
                           RedirectAttributes redirect) {
        if (cart.isEmpty()) {
            return "redirect:/cart";
        }
        if (resultDelivery.hasErrors() || resultUser.hasErrors()) {
            addCartAttributes(model);
            return "cart";
        }
        userService.saveUserAndDeliveryDetails(principal.getId(), userDetailsDto, deliveryDto);
        try {
            orderService.placeOrder(principal.getId(), cart.getProductIdAndCount());
        } catch (ProductUnavailableException e) {
            log.info("Checkout stopped: {}", e.getMessage());
            cart.remove(e.getProductId());
            redirect.addFlashAttribute("unavailable", true);
            return "redirect:/cart";
        }
        cart.clear();
        return "redirect:/?orderPlaced";
    }

    private String cartUpdated(String htmx, Model model, HttpServletResponse response) {
        if (htmx == null) {
            return "redirect:/cart";
        }
        if (cart.isEmpty()) {
            // The page changes completely (no form, no summary): let htmx reload it.
            response.setHeader("HX-Refresh", "true");
        }
        addCartAttributes(model);
        return "fragments/cart :: updated";
    }

    private void addCartAttributes(Model model) {
        model.addAttribute("cartView", orderViews.cartView(cart.getProductIdAndCount()));
    }

    @GetMapping("/userOrders")
    public String getUserOrders(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                                @RequestParam(name = "size", defaultValue = "10") Integer pageSize,
                                @RequestParam(name = "sort", defaultValue = "createdAt") String sortField,
                                @RequestParam(name = "dir", defaultValue = "desc") String sortDirection,
                                Model model, @AuthenticationPrincipal User principal) {
        Page<OrderDto> page = orderService.getOrdersOfUser(principal.getId(),
                new PageContext(pageNo, pageSize, sortField, sortDirection));
        List<OrderDto> orders = page.getContent();
        model.addAttribute("orders", orders);
        if (!orders.isEmpty()) {
            addOrderListAttributes(model, orderViews, page, pageNo, sortField, sortDirection);
        }
        return "user-orders";
    }

    /**
     * Model attributes shared by the user and admin order lists.
     */
    public static void addOrderListAttributes(Model model, OrderViews views, Page<OrderDto> page, int pageNo,
                                              String sortField, String sortDirection) {
        List<OrderDto> orders = page.getContent();
        model.addAttribute("productsListForEachOrder", views.productsPerOrder(orders));
        model.addAttribute("listOfProductIdAndCount", views.productIdAndCountPerOrder(orders));
        model.addAttribute("currentPage", pageNo);
        model.addAttribute("totalPages", page.getTotalPages());
        model.addAttribute("totalItems", page.getTotalElements());
        model.addAttribute("sortField", sortField);
        model.addAttribute("sortDir", sortDirection);
        model.addAttribute("reverseSortDir",
                Sort.Direction.ASC.name().equalsIgnoreCase(sortDirection) ? "desc" : "asc");
    }
}
