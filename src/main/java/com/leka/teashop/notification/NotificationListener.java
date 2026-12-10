package com.leka.teashop.notification;

import com.leka.teashop.account.AccountEmailEvent;
import com.leka.teashop.account.AddressOfDeliveryMapper;
import com.leka.teashop.account.User;
import com.leka.teashop.account.UserMapper;
import com.leka.teashop.account.UserService;
import com.leka.teashop.ordering.OrderDto;
import com.leka.teashop.ordering.OrderPlacedEvent;
import com.leka.teashop.ordering.OrderService;
import com.leka.teashop.ordering.OrderViews;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

import static com.leka.teashop.notification.EmailService.subject;
import static com.leka.teashop.notification.Subjects.*;

/**
 * Sends e-mails after the transaction that triggered them has committed, on a background
 * thread, so a slow or failing mail server never breaks registration or checkout.
 * Links are built from the configured base URL, never from the request's Host header.
 */
@Log4j2
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final EmailService emailService;
    private final EmailPropertiesConfig properties;
    private final UserService userService;
    private final UserMapper userMapper;
    private final AddressOfDeliveryMapper addressMapper;
    private final OrderService orderService;
    private final OrderViews orderViews;

    @Value("${app.base-url}")
    private String baseUrl;

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onAccountEmail(AccountEmailEvent event) {
        try {
            User user = userService.getUser(event.userId());
            if (event instanceof AccountEmailEvent.VerificationRequested verification) {
                sendVerification(user, verification.renewal());
            } else if (event instanceof AccountEmailEvent.PasswordResetRequested) {
                sendPasswordReset(user);
            }
        } catch (RuntimeException e) {
            log.error("Cannot send account e-mail {}", event, e);
        }
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onOrderPlaced(OrderPlacedEvent event) {
        try {
            OrderDto order = orderService.getOrder(event.orderId());
            User user = userService.getUser(order.getUserId());
            Map<String, Object> variables = new HashMap<>();
            variables.put("user", userMapper.toDto(user));
            variables.put("products", orderViews.productsOf(order));
            variables.put("productIdAndCount", order.getProductIdAndCount());
            variables.put("address", addressMapper.toDto(user.getAddressOfDelivery()));
            emailService.sendHtml(user.getEmail(),
                    subject(SUBJECT_ORDER_COMPLETION_EMAIL_EN, SUBJECT_ORDER_COMPLETION_EMAIL_UKR),
                    "order-details", variables);
            variables.put("ordersInProcess", baseUrl + "/ordersInProcess");
            emailService.sendHtml(emailService.adminEmail(),
                    subject(SUBJECT_NEW_ORDER_EMAIL_EN, SUBJECT_NEW_ORDER_EMAIL_UKR),
                    "new-order-from-user", variables);
        } catch (RuntimeException e) {
            log.error("Cannot send e-mails for order {}", event.orderId(), e);
        }
    }

    private void sendVerification(User user, boolean renewal) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("user", userMapper.toDto(user));
        variables.put("link", baseUrl + "/verifyEmail?token=" + user.getVerificationToken());
        variables.put("timeToLive", properties.getTimeToLiveForRegistrationLink());
        variables.put("createdAt", user.getCreatedAt().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm")));
        if (renewal) {
            emailService.sendHtml(user.getEmail(),
                    subject(SUBJECT_RENEW_LINK_EMAIL_EN, SUBJECT_RENEW_LINK_EMAIL_UKR),
                    "user-renew-link-email", variables);
        } else {
            emailService.sendHtml(user.getEmail(),
                    subject(SUBJECT_VERIFICATION_EMAIL_EN, SUBJECT_VERIFICATION_EMAIL_UKR),
                    "user-verification-email", variables);
        }
    }

    private void sendPasswordReset(User user) {
        Map<String, Object> variables = Map.of(
                "user", userMapper.toDto(user),
                "link", baseUrl + "/confirmReset?token=" + user.getPasswordResetToken(),
                "timeToLive", properties.getTimeToLiveForPasswordResetLink());
        emailService.sendHtml(user.getEmail(),
                subject(SUBJECT_RESET_PASSWORD_EMAIL_EN, SUBJECT_RESET_PASSWORD_EMAIL_UKR),
                "reset-password-email", variables);
    }
}
