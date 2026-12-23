package com.lazurde.einvoice.core;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import static com.lazurde.einvoice.core.InvoiceDtos.*;

@RestController @Profile("core") @RequestMapping("/api/v1/legal-entities/{entity}/invoices")
public class InvoiceController {
    private final InvoiceService service;
    public InvoiceController(InvoiceService service){this.service=service;}
    @Operation(summary="Create a synthetic invoice and enqueue local processing")
    @PostMapping
    public ResponseEntity<InvoiceView> create(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@RequestHeader(value="Idempotency-Key",required=false) String idem,@Valid @RequestBody CreateInput input){var result=service.create(jwt,entity,idem,input);
        return ResponseEntity.status(result.replay()?HttpStatus.OK:HttpStatus.CREATED).body(result.invoice());}
    @Operation(summary="List entity-scoped invoices") @GetMapping
    public PageView<InvoiceService.Listing> list(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,
        @RequestParam(required=false) String query,@RequestParam(required=false) String type,@RequestParam(required=false) String status,
        @RequestParam(required=false) UUID branch,@RequestParam(required=false) UUID customer,
        @RequestParam(required=false) java.time.LocalDate from,@RequestParam(required=false) java.time.LocalDate to,
        @RequestParam(required=false) java.math.BigDecimal minimum,@RequestParam(required=false) java.math.BigDecimal maximum,
        @RequestParam(required=false) String processing){
        return service.search(jwt,entity,page,size,query,type,status,branch,customer,from,to,minimum,maximum,processing);
    }
    @Operation(summary="Retrieve an entity-scoped invoice") @GetMapping("/{invoice}")
    public InvoiceView get(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){return service.get(jwt,entity,invoice);}
    @GetMapping("/{invoice}/processing")
    public InvoiceService.Processing processing(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){
        return service.processing(jwt,entity,invoice);
    }
    @GetMapping("/{invoice}/preview.pdf")
    public ResponseEntity<byte[]> preview(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID invoice){
        byte[] pdf=InvoicePreview.render(service.get(jwt,entity,invoice));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION,"inline; filename=\"lazurde-receipt-preview.pdf\"").body(pdf);
    }
}
