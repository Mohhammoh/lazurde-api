package com.lazurde.einvoice.core;

import jakarta.validation.constraints.*;
import java.util.*;
import java.time.Instant;

public final class CoreDtos {
    private CoreDtos() {}
    public record OrganizationInput(@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,40}") String code,@NotBlank @Size(max=200) String name) {}
    public record OrganizationView(UUID id,String code,String name) {}
    public record EntityInput(@NotNull UUID organizationId,@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,40}") String code,@NotBlank @Size(max=200) String name,@NotNull @Pattern(regexp="SA|AE") String country,@Size(max=40) String taxIdentifier) {}
    public record EntityView(UUID id,UUID organizationId,String code,String name,String country,String taxIdentifier) {}
    public record BranchInput(@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,40}") String code,@NotBlank @Size(max=200) String name) {}
    public record BranchView(UUID id,UUID entityId,String code,String name) {}
    public record CustomerInput(@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,40}") String externalCode,@NotBlank @Size(max=200) String name,@Size(max=40) String taxIdentifier) {}
    public record CustomerView(UUID id,UUID entityId,String externalCode,String name,String taxIdentifier) {}
    public record SourceApplicationInput(@NotBlank @Pattern(regexp="[A-Z0-9_-]{1,40}") String code,@NotBlank @Size(max=200) String name) {}
    public record SourceApplicationView(UUID id,UUID entityId,String code,String name) {}
    public record MemberInput(@NotBlank @Size(max=200) String subject,@NotBlank @Size(max=200) String displayName,@NotNull @Pattern(regexp="ENTITY_ADMIN|FINANCE|AUDITOR") String role) {}
    public record MemberView(UUID userId,String subject,String displayName,String role) {}
    public record AuditView(UUID id,UUID actorId,String actorDisplayName,String action,UUID resourceId,Instant occurredAt,String result) {}
    public record PageView<T>(List<T> items,int page,int size,long total) {}
    public record MeView(String subject,String displayName,boolean platformAdmin,List<EntityView> entities) {}
}
