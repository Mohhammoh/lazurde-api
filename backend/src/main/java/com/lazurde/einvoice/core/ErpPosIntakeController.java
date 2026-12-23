package com.lazurde.einvoice.core;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
import static com.lazurde.einvoice.core.ErpPosDtos.*;

@RestController @Profile("core")
@RequestMapping("/api/v1/legal-entities/{entity}/integrations/erp-pos")
@Tag(name="ERP/POS integration")
public class ErpPosIntakeController {
    private final ErpPosIntakeService service;
    public ErpPosIntakeController(ErpPosIntakeService service){this.service=service;}

    @Operation(summary="Get the versioned ERP/POS invoice intake contract")
    @GetMapping("/contract")
    public Contract contract(){return service.contract();}

    @Operation(summary="Accept an entity-scoped ERP/POS invoice for local processing")
    @PostMapping("/invoices")
    public ResponseEntity<IntakeResponse> intake(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,
        @RequestHeader("Idempotency-Key") String idempotencyKey,@Valid @RequestBody IntakeInput input){
        var result=service.ingest(jwt,entity,idempotencyKey,input);
        return ResponseEntity.status(result.replay()?HttpStatus.OK:HttpStatus.ACCEPTED).body(result);
    }
}
