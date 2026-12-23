package com.lazurde.einvoice.core;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public final class InvoiceDtos {
    private InvoiceDtos() {}
    public record LineInput(@NotBlank @Size(max=500) String description, @NotNull @Digits(integer=13,fraction=6) @DecimalMin("0.000001") BigDecimal quantity,
        @NotBlank @Size(max=10) String unitCode, @NotNull @Digits(integer=13,fraction=6) @DecimalMin("0.00") BigDecimal unitPrice,
        @NotNull @Digits(integer=13,fraction=6) @DecimalMin("0.00") BigDecimal discount, @NotBlank @Pattern(regexp="S|Z|E|O") String taxCategory,
        @NotNull @DecimalMin("0.00") @Digits(integer=3,fraction=4) @DecimalMax("100.00") BigDecimal taxRate) {}
    public record CreateInput(@NotNull UUID branchId,@NotNull UUID customerId,@NotBlank @Size(max=80) String sourceSystem,
        @NotBlank @Size(max=80) String sourceNumber,@NotBlank @Pattern(regexp="[A-Z]{3}") String currency,
        @Pattern(regexp="INVOICE|CREDIT_NOTE|DEBIT_NOTE") String documentType,@Pattern(regexp="OUTBOUND|INBOUND") String direction,
        UUID originalInvoiceId,@Size(max=500) String noteReason,@NotEmpty @Size(max=200) List<@NotNull @Valid LineInput> lines) {}
    public record LineView(int lineNumber,String description,BigDecimal quantity,String unitCode,BigDecimal unitPrice,BigDecimal discount,
        String taxCategory,BigDecimal taxRate,BigDecimal netAmount,BigDecimal taxAmount,BigDecimal grossAmount) {}
    public record TaxView(String taxCategory,BigDecimal taxRate,BigDecimal taxableAmount,BigDecimal taxAmount) {}
    public record InvoiceView(UUID id,UUID entityId,UUID branchId,UUID customerId,String documentType,String direction,String sourceSystem,
        String sourceNumber,String currency,BigDecimal subtotal,BigDecimal taxTotal,BigDecimal grandTotal,String validationStatus,
        String regulatoryStatus,Instant issueTime,Instant createdAt,List<LineView> lines,List<TaxView> taxes) {}
    public record PageView<T>(List<T> items,int page,int size,long total) {}
}
