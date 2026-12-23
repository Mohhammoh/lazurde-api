package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController @Profile("core")
@RequestMapping("/api/v1/legal-entities/{entity}/dashboard")
public class DashboardController {
    private final InvoiceService invoices;
    public DashboardController(InvoiceService invoices){this.invoices=invoices;}
    @GetMapping public InvoiceService.DashboardSummary summary(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){
        return invoices.summary(jwt,entity);
    }
}
