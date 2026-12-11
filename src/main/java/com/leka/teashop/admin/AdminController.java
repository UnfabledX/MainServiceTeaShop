package com.leka.teashop.admin;

import com.leka.teashop.account.AddressOfDeliveryDto;
import com.leka.teashop.account.AddressOfDeliveryService;
import com.leka.teashop.account.User;
import com.leka.teashop.account.UserDetailsDtoForAdmin;
import com.leka.teashop.account.UserService;
import com.leka.teashop.common.PageContext;
import com.leka.teashop.common.Pager;
import com.leka.teashop.integration.google.ProductImportService;
import com.leka.teashop.ordering.OrderDto;
import com.leka.teashop.ordering.OrderService;
import com.leka.teashop.ordering.OrderStatus;
import com.leka.teashop.ordering.OrderView;
import com.leka.teashop.ordering.OrderViews;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.leka.teashop.ordering.OrderStatus.IN_PROGRESS;

/**
 * The admin panel, customers and orders.
 */
@Controller
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    static final int USERS_PAGE_SIZE = 20;
    static final int ORDERS_PAGE_SIZE = 10;
    private static final Set<String> ORDER_LISTS = Set.of("/allOrders", "/ordersInProcess");
    private static final List<String> NOTICES = List.of("changed", "saved", "lang");

    private final UserService userService;
    private final AddressOfDeliveryService deliveryService;
    private final OrderService orderService;
    private final OrderViews orderViews;
    private final ProductImportService importService;

    @GetMapping("/adminPanel")
    public String getAdminPanel(Model model) {
        model.addAttribute("newOrders", orderService.getOrdersByStatus(IN_PROGRESS,
                new PageContext(1, 1, "createdAt", "asc")).getTotalElements());
        model.addAttribute("importAvailable", importService.isAvailable());
        return "admin-panel";
    }

    // ---------- customers ----------

    @GetMapping("/allUsers")
    public String getAllUsers(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                              @RequestParam(name = "sort", defaultValue = "createdAt") String sortField,
                              @RequestParam(name = "dir", defaultValue = "desc") String sortDirection,
                              Model model, HttpServletRequest request) {
        Page<UserDetailsDtoForAdmin> page =
                userService.getAllUsers(Math.max(pageNo, 1), USERS_PAGE_SIZE, sortField, sortDirection);
        model.addAttribute("users", page.getContent());
        model.addAttribute("total", page.getTotalElements());
        model.addAttribute("pager", Pager.of(pageNo, page.getTotalPages(), request));
        return "list-of-users";
    }

    @GetMapping("/editUser/{id}")
    public String changeUser(@PathVariable("id") Long userId, @AuthenticationPrincipal User admin, Model model) {
        UserDetailsDtoForAdmin user = userService.findById(userId);
        AddressOfDeliveryDto address = user.getAddressOfDelivery();
        model.addAttribute("self", isSelf(admin, userId));
        return showUser(user, address == null ? new AddressOfDeliveryDto() : address, model);
    }

    /**
     * Saves the account, personal details and delivery address in one go. The address is saved
     * when the customer has one already or the admin filled any of its fields; left empty for a
     * customer without one, it is not created and not checked. Admins cannot change their own role
     * or status, so nobody locks themselves out of the admin pages.
     */
    @PostMapping("/editUser/{id}")
    public String applyUserEdition(@PathVariable("id") Long userId,
                                   @Valid @ModelAttribute("user") UserDetailsDtoForAdmin userDto,
                                   BindingResult userResult,
                                   @Valid @ModelAttribute("address") AddressOfDeliveryDto address,
                                   BindingResult addressResult,
                                   @AuthenticationPrincipal User admin, Model model) {
        UserDetailsDtoForAdmin saved = userService.findById(userId);
        userDto.setId(userId);
        boolean self = isSelf(admin, userId);
        if (self) {
            userDto.setRole(saved.getRole());
            userDto.setAccountStatus(saved.getAccountStatus());
        }
        model.addAttribute("self", self);
        if (userService.userNameTakenByAnother(userId, userDto.getUserName())) {
            userResult.rejectValue("userName", "admin.user.loginTaken");
        }
        if (userService.emailTakenByAnother(userId, userDto.getEmail())) {
            userResult.rejectValue("email", "admin.user.emailTaken");
        }
        AddressOfDeliveryDto savedAddress = saved.getAddressOfDelivery();
        boolean withAddress = savedAddress != null || entered(address);
        if (userResult.hasErrors() || (withAddress && addressResult.hasErrors())) {
            userDto.setCreatedAt(saved.getCreatedAt());
            userDto.setUpdatedAt(saved.getUpdatedAt());
            userDto.setAddressOfDelivery(savedAddress);
            if (!withAddress) {
                // an empty address is not an error: drop its messages
                model.asMap().remove(BindingResult.MODEL_KEY_PREFIX + "address");
            }
            return showUser(userDto, address, model);
        }
        userService.updateUserDetails(userDto);
        if (savedAddress != null) {
            address.setId(savedAddress.getId());
            deliveryService.updateAddressDelivery(address);
        } else if (withAddress) {
            address.setId(null);
            deliveryService.createAddressDelivery(address, userId);
        }
        return "redirect:/editUser/" + userId + "?saved";
    }

    private static String showUser(UserDetailsDtoForAdmin user, AddressOfDeliveryDto address, Model model) {
        model.addAttribute("user", user);
        model.addAttribute("address", address);
        model.addAttribute("hasAddress", user.getAddressOfDelivery() != null);
        return "edit-user";
    }

    private static boolean isSelf(User admin, Long userId) {
        return admin != null && userId.equals(admin.getId());
    }

    private static boolean entered(AddressOfDeliveryDto address) {
        return StringUtils.isNotBlank(address.getCountry()) || StringUtils.isNotBlank(address.getRegion())
               || StringUtils.isNotBlank(address.getCity()) || address.getNumberOfDepartment() != null
               || address.getZipCode() != null || StringUtils.isNotBlank(address.getDeliveryDetails());
    }

    // ---------- orders ----------

    /**
     * All orders newest first, or only those in progress oldest first: the order they are sent in.
     */
    @GetMapping({"/allOrders", "/ordersInProcess"})
    public String getAllOrdersFromAllUsers(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                                           @RequestParam(name = "changed", required = false) Long changed,
                                           Model model, HttpServletRequest request) {
        boolean inProgressOnly = request.getRequestURI().endsWith("/ordersInProcess");
        int current = Math.max(pageNo, 1);
        Page<OrderDto> page = inProgressOnly
                ? orderService.getOrdersByStatus(IN_PROGRESS, new PageContext(current, ORDERS_PAGE_SIZE, "createdAt", "asc"))
                : orderService.getAllOrders(new PageContext(current, ORDERS_PAGE_SIZE, "createdAt", "desc"));
        List<OrderView> orders = orderViews.orderViews(page.getContent());
        Map<Long, UserDetailsDtoForAdmin> customers = new HashMap<>();
        orders.stream().map(OrderView::userId).distinct()
                .forEach(id -> customers.put(id, userService.findById(id)));
        model.addAttribute("orders", orders);
        model.addAttribute("customers", customers);
        model.addAttribute("inProgressOnly", inProgressOnly);
        model.addAttribute("changed", changed);
        model.addAttribute("total", page.getTotalElements());
        model.addAttribute("pager", Pager.of(pageNo, page.getTotalPages(), request));
        model.addAttribute("back", clean(UriComponentsBuilder.fromPath(request.getRequestURI())
                .query(request.getQueryString())));
        return "admin-orders";
    }

    @PostMapping({"/changeOrderStatus/{id}", "/changeInProgressStatus/{id}"})
    public String changeOrderStatus(@PathVariable("id") Long orderId,
                                    @RequestParam("status") OrderStatus orderStatus,
                                    @RequestParam(name = "back", required = false) String back) {
        orderService.updateStatus(orderId, orderStatus);
        return "redirect:" + backToOrders(back) + (backToOrders(back).contains("?") ? "&" : "?")
               + "changed=" + orderId;
    }

    /** The order list the admin came from; anything else gives the list of all orders. */
    static String backToOrders(String back) {
        if (back == null || back.isBlank()) {
            return "/allOrders";
        }
        try {
            UriComponents uri = UriComponentsBuilder.fromUriString(back).build();
            if (uri.getScheme() != null || uri.getHost() != null || !ORDER_LISTS.contains(uri.getPath())) {
                return "/allOrders";
            }
            return clean(UriComponentsBuilder.fromPath(uri.getPath()).query(uri.getQuery()));
        } catch (IllegalArgumentException e) {
            return "/allOrders";
        }
    }

    private static String clean(UriComponentsBuilder uri) {
        NOTICES.forEach(uri::replaceQueryParam);
        return uri.build().toUriString();
    }
}
