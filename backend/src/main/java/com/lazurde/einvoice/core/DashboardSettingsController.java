package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import java.util.*;
import static com.lazurde.einvoice.core.DashboardService.*;

@RestController @Profile("core") @RequestMapping("/api/v1/legal-entities/{entity}/dashboard")
public class DashboardSettingsController {
    private final DashboardService service;
    public DashboardSettingsController(DashboardService service){this.service=service;}
    @GetMapping("/preferences") public Preferences preferences(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.preferences(jwt,entity);}
    @PutMapping("/preferences") public Preferences update(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@Valid @RequestBody Preferences input){return service.update(jwt,entity,input);}
    @GetMapping("/integration") public Integration integration(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.integration(jwt,entity);}
    @GetMapping("/notifications") public List<Notification> notifications(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.notifications(jwt,entity);}
    @GetMapping("/invoices/{invoice}/delivery") public DeliveryDetail delivery(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){
        return service.delivery(jwt,entity,invoice);
    }
}
