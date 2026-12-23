package com.lazurde.einvoice.core;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import static com.lazurde.einvoice.core.InvoiceDtos.LineInput;
import static com.lazurde.einvoice.core.InvoiceDtos.InvoiceView;

/** Stable boundary contract for ERP/POS producers. */
public final class ErpPosDtos {
    private ErpPosDtos() {}

    public record IntakeInput(
        @NotBlank @Pattern(regexp="[A-Z0-9_-]{1,40}") String sourceApplication,
        @NotBlank @Size(max=80) String externalInvoiceNumber,
        @NotNull UUID branchId,
        @NotNull UUID customerId,
        @NotBlank @Pattern(regexp="[A-Z]{3}") String currency,
        @Pattern(regexp="INVOICE|CREDIT_NOTE|DEBIT_NOTE") String documentType,
        @Pattern(regexp="OUTBOUND|INBOUND") String direction,
        UUID originalInvoiceId,
        @Size(max=500) String noteReason,
        @NotEmpty @Size(max=200) List<@NotNull @Valid LineInput> lines
    ) {}

    public record IntakeResponse(UUID invoiceId, String sourceApplication, String externalInvoiceNumber,
                                 String status, boolean replay, InvoiceView invoice) {}

    public record Contract(String name, String version, String transport, String authentication,
                           String idempotency, String scope, String regulatoryStatus) {}
}
