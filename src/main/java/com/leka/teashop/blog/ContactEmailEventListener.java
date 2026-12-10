package com.leka.teashop.blog;

import com.leka.teashop.notification.EmailPropertiesConfig;
import com.leka.teashop.notification.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Log4j2
@Component
@RequiredArgsConstructor
public class ContactEmailEventListener {

    private final EmailService emailService;
    private final EmailPropertiesConfig properties;

    @Async
    @EventListener
    public void handleEvent(ContactEmailEvent event) {
        try {
            emailService.sendPlainToAdmin(properties.getBlogSourceAddress(),
                    "A new contact message from NotkaTea Blog!", event.getContact().toString());
            log.info("Contact message sent to the admin");
        } catch (RuntimeException e) {
            log.error("Cannot send contact message", e);
        }
    }
}
