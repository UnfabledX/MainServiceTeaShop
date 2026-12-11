package com.leka.teashop.content;

import org.springframework.security.access.prepost.PreAuthorize;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
@RequiredArgsConstructor
public class InfoController {

    private final InfoService infoService;

    @GetMapping("/payment-and-delivery")
    public String getPaymentAndDeliveryInfo(Model model) {
        PaymentAndDeliveryInfoDto info = infoService.getLastContent();
        model.addAttribute("info", info);
        model.addAttribute("infoHtml", contentInVisitorsLanguage(info));
        return "payment-and-delivery";
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/changePaymentAndDeliveryContent")
    public String changePaymentAndDeliveryContent(@Valid @ModelAttribute("info") PaymentAndDeliveryInfoDto infoDto,
                                                  BindingResult result, Model model) {
        if (result.hasErrors()) {
            model.addAttribute("infoHtml", contentInVisitorsLanguage(infoService.getLastContent()));
            return "payment-and-delivery";
        }
        infoService.changeAndSavePaymentAndDeliveryContent(infoDto);
        return "redirect:/payment-and-delivery?saved";
    }

    private static String contentInVisitorsLanguage(PaymentAndDeliveryInfoDto info) {
        boolean english = "en".equals(LocaleContextHolder.getLocale().getLanguage());
        String content = english ? info.getContentEU() : info.getContentUA();
        return content == null ? "" : content;
    }
}
