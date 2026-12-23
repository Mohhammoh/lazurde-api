package com.lazurde.einvoice.core;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import static com.lazurde.einvoice.core.SimulatedAuthorityService.*;

@RestController @Profile("core") @ConditionalOnProperty(name="lazurde.simulation.enabled",havingValue="true")
@RequestMapping("/api/v1/legal-entities/{entity}/simulation")
public class SimulatedAuthorityController {
    private final SimulatedAuthorityService service;
    public SimulatedAuthorityController(SimulatedAuthorityService service){this.service=service;}
    public record ArchiveInput(@NotBlank @Size(max=2_000_000) String xml){}
    public record SubmitInput(@NotNull @Pattern(regexp="CLEARANCE|REPORTING") String mode,
                              @NotNull @Pattern(regexp="ACCEPT|REJECT|TIMEOUT") String scenario){}
    @PostMapping("/credentials/renew")
    public Credential renew(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.renew(jwt,entity);}
    @GetMapping("/credentials/active")
    public Credential credential(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.credential(jwt,entity);}
    @GetMapping("/credentials/active/csr")
    public ResponseEntity<byte[]> csr(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/pkcs10")).cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"synthetic.csr\"").body(service.csr(jwt,entity));
    }
    @PostMapping("/invoices/{invoice}/archive")
    public Map<String,UUID> archive(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice,
        @Valid @RequestBody ArchiveInput input){return Map.of("archiveId",service.archive(jwt,entity,invoice,input.xml()));}
    @GetMapping("/invoices/{invoice}/archive")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"synthetic-invoice.xml\"")
            .header("X-Content-Type-Options","nosniff").body(service.download(jwt,entity,invoice));
    }
    @PostMapping("/invoices/{invoice}/submit")
    public Delivery submit(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice,
        @Valid @RequestBody SubmitInput input){return service.submit(jwt,entity,invoice,input.mode(),input.scenario());}
    @PostMapping("/invoices/{invoice}/reconcile")
    public Delivery reconcile(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){
        return service.reconcile(jwt,entity,invoice);
    }
    @GetMapping("/invoices/{invoice}/status")
    public Delivery status(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){
        return service.status(jwt,entity,invoice);
    }
    @GetMapping("/invoices/{invoice}/history")
    public List<Event> history(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){
        return service.history(jwt,entity,invoice);
    }
}
