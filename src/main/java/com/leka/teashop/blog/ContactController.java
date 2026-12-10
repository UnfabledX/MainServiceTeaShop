package com.leka.teashop.blog;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/blog")
@RequiredArgsConstructor
public class ContactController {

    private final ApplicationEventPublisher publisher;
    private final ContactRateLimiter rateLimiter;

    @GetMapping("/contact")
    public String getContacts(@ModelAttribute("contactDto") ContactDto contactDto) {
        return "blog/contact";
    }

    @PostMapping("/sendContactMessage")
    public String sendContactMessage(@Valid @ModelAttribute("contactDto") ContactDto contactDto,
                                     BindingResult bindingResult, HttpServletRequest request) {
        if (bindingResult.hasErrors()) {
            return "blog/contact";
        }
        if (!rateLimiter.tryAcquire(request.getRemoteAddr())) {
            return "redirect:/blog/contact?counterLimitReached";
        }
        publisher.publishEvent(new ContactEmailEvent(contactDto));
        return "redirect:/blog/contact?success";
    }
}
