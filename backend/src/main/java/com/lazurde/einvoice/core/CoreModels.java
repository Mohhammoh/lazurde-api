package com.lazurde.einvoice.core;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

// Package-private persistence models. API responses are immutable DTOs.
@Entity @Table(name="organization")
class Organization {
    @Id UUID id;
    @Column(nullable=false,length=40) String code;
    @Column(nullable=false,length=200) String name;
    protected Organization() {}
    Organization(String code,String name){this.id=UUID.randomUUID();this.code=code;this.name=name;}
}
@Entity @Table(name="legal_entity")
class LegalEntity {
    @Id UUID id;
    @Column(nullable=false) UUID organizationId;
    @Column(nullable=false,length=40) String code;
    @Column(nullable=false,length=200) String name;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR)
    @Column(nullable=false,length=2) String country;
    @Column(length=40) String taxIdentifier;
    protected LegalEntity() {}
    LegalEntity(UUID org,String code,String name,String country,String tax){id=UUID.randomUUID();organizationId=org;this.code=code;this.name=name;this.country=country;taxIdentifier=tax;}
}
@Entity @Table(name="app_user")
class AppUser {
    @Id UUID id;
    @Column(nullable=false,length=500) String issuer;
    @Column(nullable=false,length=200) String subject;
    @Column(nullable=false,length=200) String displayName;
    @Column(nullable=false) boolean enabled;
    @Column(nullable=false) boolean platformAdmin;
    protected AppUser() {}
    AppUser(String issuer,String subject,String name){id=UUID.randomUUID();this.issuer=issuer;this.subject=subject;displayName=name;enabled=true;}
}
@Entity @Table(name="branch")
class Branch {
    @Id UUID id;
    @Column(nullable=false) UUID entityId;
    @Column(nullable=false,length=40) String code;
    @Column(nullable=false,length=200) String name;
    protected Branch() {}
    Branch(UUID entity,String code,String name){id=UUID.randomUUID();entityId=entity;this.code=code;this.name=name;}
}
@Entity @Table(name="customer")
class Customer {
    @Id UUID id;
    @Column(nullable=false) UUID entityId;
    @Column(nullable=false,length=40) String externalCode;
    @Column(nullable=false,length=200) String name;
    @Column(length=40) String taxIdentifier;
    protected Customer() {}
    Customer(UUID entity,String code,String name,String tax){id=UUID.randomUUID();entityId=entity;externalCode=code;this.name=name;taxIdentifier=tax;}
}
@Entity @Table(name="audit_log")
class AuditLog {
    @Id UUID id;
    UUID entityId;
    @Column(nullable=false) UUID actorId;
    @Column(nullable=false,length=80) String action;
    @Column(nullable=false) UUID resourceId;
    @Column(nullable=false) Instant occurredAt;
    @Column(nullable=false,length=20) String result;
    protected AuditLog() {}
    AuditLog(UUID entity,UUID actor,String action,UUID resource){id=UUID.randomUUID();entityId=entity;actorId=actor;this.action=action;resourceId=resource;occurredAt=Instant.now();result="SUCCESS";}
}
