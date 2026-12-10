package com.leka.teashop.admin;

import com.leka.teashop.common.PageContext;
import com.leka.teashop.ordering.OrderController;
import com.leka.teashop.ordering.OrderService;
import com.leka.teashop.ordering.OrderViews;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.util.UriUtils;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;

import com.leka.teashop.ordering.OrderStatus;
import com.leka.teashop.account.AddressOfDeliveryDto;
import com.leka.teashop.ordering.OrderDto;
import com.leka.teashop.account.UserDetailsDtoForAdmin;
import com.leka.teashop.account.AddressOfDeliveryService;

import com.leka.teashop.account.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.leka.teashop.ordering.OrderStatus.IN_PROGRESS;
@Controller
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Value("${web.pageable.default-page-size}")
    private int defaultPageSize;
    private final UserService userService;
    private final AddressOfDeliveryService deliveryService;
    private final OrderService orderService;
    private final OrderViews orderViews;

    @GetMapping("/adminPanel")
    public String getAdminPanel() {
        return "admin-panel";
    }

    @GetMapping("/allUsers")
    public String getAllUsers(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                              @RequestParam(name = "size", required = false) Integer pageSize,
                              @RequestParam(name = "sort", defaultValue = "createdAt") String sortField,
                              @RequestParam(name = "dir", defaultValue = "asc") String sortDirection,
                              Model model) {
        if (pageSize == null) {
            pageSize = defaultPageSize;
        }
        Page<UserDetailsDtoForAdmin> usersPage = userService.getAllUsers(pageNo, pageSize, sortField, sortDirection);
        List<UserDetailsDtoForAdmin> userDetailsDtoForAdmins = usersPage.getContent();

        model.addAttribute("users", userDetailsDtoForAdmins);

        model.addAttribute("currentPage", pageNo);
        model.addAttribute("totalPages", usersPage.getTotalPages());
        model.addAttribute("totalItems", usersPage.getTotalElements());

        model.addAttribute("sortField", sortField);
        model.addAttribute("sortDir", sortDirection);
        model.addAttribute("reverseSortDir",
                Sort.Direction.ASC.name().equalsIgnoreCase(sortDirection) ? "desc" : "asc");
        return "list-of-users";
    }

    @GetMapping("/editAddress/{id}")
    public String editAddress(@PathVariable("id") Long deliveryId, Model model) {
        AddressOfDeliveryDto deliveryDto = deliveryService.findById(deliveryId);
        model.addAttribute("address", deliveryDto);
        model.addAttribute("userId", null);
        return "edit-create-address";
    }

    @PostMapping("/editAddress")
    public String changeUserDelivery(@Valid @ModelAttribute("address") AddressOfDeliveryDto deliveryDto,
                                     BindingResult result, Model model) {
        if (result.hasErrors()) {
            model.addAttribute("address", deliveryDto);
            model.addAttribute("userId", null);
            return "edit-create-address";
        }
        deliveryService.updateAddressDelivery(deliveryDto);
        return "redirect:/allUsers?success";
    }

    @GetMapping("/createAddress/{id}")
    public String createAddress(@PathVariable("id") Long userId, Model model) {
        model.addAttribute("address", new AddressOfDeliveryDto());
        model.addAttribute("userId", userId);
        return "edit-create-address";
    }

    @PostMapping("/createAddress/{id}")
    public String createUserDelivery(@PathVariable("id") Long userId,
                                     @Valid @ModelAttribute("address") AddressOfDeliveryDto deliveryDto,
                                     BindingResult result, Model model) {
        if (result.hasErrors()) {
            model.addAttribute("address", deliveryDto);
            model.addAttribute("userId", userId);
            return "redirect:/createAddress/" + userId;
        }
        deliveryService.createAddressDelivery(deliveryDto, userId);
        return "redirect:/allUsers?success";
    }

    @GetMapping("/editUser/{id}")
    public String changeUser(@PathVariable("id") Long userId, Model model) {
        UserDetailsDtoForAdmin userDto = userService.findById(userId);
        model.addAttribute("user", userDto);
        return "edit-user";
    }

    @PostMapping("/editUser")
    public String applyUserEdition(@Valid @ModelAttribute("user") UserDetailsDtoForAdmin userDto,
                                   BindingResult result, Model model) {
        if (result.hasErrors()) {
            model.addAttribute("user", userDto);
            return "edit-user";
        }
        userService.updateUserDetails(userDto);
        return "redirect:/allUsers?success";
    }

    @GetMapping({"/allOrders", "/ordersInProcess"})
    public String getAllOrdersFromAllUsers(@RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                                           @RequestParam(name = "size", defaultValue = "10") Integer pageSize,
                                           @RequestParam(name = "sort", defaultValue = "createdAt") String sortField,
                                           @RequestParam(name = "dir", defaultValue = "asc") String sortDirection,
                                           Model model, HttpServletRequest request) {
        boolean inProgressOnly = request.getRequestURI().endsWith("/ordersInProcess");
        PageContext context = new PageContext(pageNo, pageSize, sortField, sortDirection);
        Page<OrderDto> page = inProgressOnly
                ? orderService.getOrdersByStatus(IN_PROGRESS, context)
                : orderService.getAllOrders(context);
        List<OrderDto> orders = page.getContent();
        Map<Long, UserDetailsDtoForAdmin> usersById = new HashMap<>();
        orders.stream().map(OrderDto::getUserId).distinct()
                .forEach(id -> usersById.put(id, userService.findById(id)));
        List<UserDetailsDtoForAdmin> users = orders.stream().map(o -> usersById.get(o.getUserId())).toList();
        model.addAttribute("orders", orders);
        model.addAttribute("users", users);
        model.addAttribute("addresses", users.stream().map(UserDetailsDtoForAdmin::getAddressOfDelivery).toList());
        OrderController.addOrderListAttributes(model, orderViews, page, pageNo, sortField, sortDirection);
        return inProgressOnly ? "list-of-orders-in-progress" : "list-of-orders-for-admin";
    }

    @PostMapping({"/changeOrderStatus/{id}", "/changeInProgressStatus/{id}"})
    public String changeOrderStatus(@PathVariable("id") Long orderId,
                                    @RequestParam("status") OrderStatus orderStatus,
                                    @RequestParam(name = "page", defaultValue = "1") Integer pageNo,
                                    @RequestParam(name = "size", defaultValue = "10") Integer pageSize,
                                    @RequestParam(name = "sort", defaultValue = "createdAt") String sortField,
                                    @RequestParam(name = "dir", defaultValue = "asc") String sortDirection,
                                    HttpServletRequest request) {
        orderService.updateStatus(orderId, orderStatus);
        String list = request.getRequestURI().contains("/changeInProgressStatus/") ? "ordersInProcess" : "allOrders";
        return "redirect:/" + list + "?page=" + pageNo + "&size=" + pageSize
               + "&sort=" + UriUtils.encode(sortField, StandardCharsets.UTF_8)
               + "&dir=" + UriUtils.encode(sortDirection, StandardCharsets.UTF_8);
    }
}
