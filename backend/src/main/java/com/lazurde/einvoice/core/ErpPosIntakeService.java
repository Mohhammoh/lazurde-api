package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.UUID;
import static com.lazurde.einvoice.core.ErpPosDtos.*;
import static com.lazurde.einvoice.core.InvoiceDtos.*;

/**
 * Versioned ERP/POS boundary. It validates the producer registration and delegates
 * invoice ownership, idempotency and calculations to the core invoice service.
 */
@Service @Profile("core")
public class ErpPosIntakeService {
    private final JdbcTemplate db;
    private final InvoiceService invoices;
    public ErpPosIntakeService(JdbcTemplate db,InvoiceService invoices){this.db=db;this.invoices=invoices;}

    @Transactional
    public IntakeResponse ingest(Jwt jwt,UUID entity,String idempotencyKey,IntakeInput input){
        if(idempotencyKey==null||idempotencyKey.isBlank()||idempotencyKey.length()>160)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Idempotency-Key is required");
        invoices.authorizeIntake(jwt,entity);
        if(db.queryForObject("select count(*) from source_application where entity_id=? and code=?",
            Integer.class,entity,input.sourceApplication())!=1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Source application is not registered for this entity");
        var create=new CreateInput(input.branchId(),input.customerId(),input.sourceApplication(),
            input.externalInvoiceNumber(),input.currency(),input.documentType(),input.direction(),
            input.originalInvoiceId(),input.noteReason(),input.lines());
        var result=invoices.create(jwt,entity,idempotencyKey,create);
        return new IntakeResponse(result.invoice().id(),input.sourceApplication(),input.externalInvoiceNumber(),
            result.replay()?"REPLAYED":"ACCEPTED_FOR_LOCAL_PROCESSING",result.replay(),result.invoice());
    }

    public Contract contract(){
        return new Contract("lazurde.erp-pos.invoice-intake","v1","HTTPS JSON",
            "OAuth2/OIDC bearer token with entity-scoped ENTITY_WRITE grant",
            "Required Idempotency-Key header; replay returns the original invoice",
            "Entity-scoped ERP/POS source application registration",
            "NOT_VALIDATED");
    }
}
