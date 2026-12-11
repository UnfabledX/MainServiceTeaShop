package com.leka.teashop.integration.google;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class GoogleSyncController {

    private final ProductImportService importService;

    /**
     * Starts the import in the background and returns at once.
     */
    @PostMapping("/load")
    public String loadProducts() {
        if (!importService.isAvailable()) {
            return "redirect:/adminPanel?importOff";
        }
        importService.importFromGoogle();
        return "redirect:/allProducts?waiting";
    }
}
