CREATE TABLE organization (
    id UUID PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    CONSTRAINT organization_code_nonempty CHECK (length(trim(code)) > 0)
);
CREATE TABLE legal_entity (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organization(id),
    code VARCHAR(40) NOT NULL,
    name VARCHAR(200) NOT NULL,
    country CHAR(2) NOT NULL CHECK (country IN ('SA','AE')),
    tax_identifier VARCHAR(40),
    UNIQUE (organization_id,code)
);
CREATE INDEX ix_entity_organization ON legal_entity(organization_id);
CREATE TABLE app_user (
    id UUID PRIMARY KEY,
    issuer VARCHAR(500) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    display_name VARCHAR(200) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT true,
    platform_admin BOOLEAN NOT NULL DEFAULT false,
    UNIQUE (issuer,subject)
);
CREATE TABLE role (code VARCHAR(40) PRIMARY KEY);
CREATE TABLE permission (code VARCHAR(40) PRIMARY KEY);
CREATE TABLE role_permission (
    role_code VARCHAR(40) REFERENCES role(code),
    permission_code VARCHAR(40) REFERENCES permission(code),
    PRIMARY KEY(role_code,permission_code)
);
CREATE TABLE membership (
    user_id UUID REFERENCES app_user(id),
    entity_id UUID REFERENCES legal_entity(id),
    role_code VARCHAR(40) REFERENCES role(code),
    PRIMARY KEY(user_id,entity_id,role_code)
);
CREATE INDEX ix_membership_entity ON membership(entity_id,user_id);
CREATE TABLE branch (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES legal_entity(id),
    code VARCHAR(40) NOT NULL,
    name VARCHAR(200) NOT NULL,
    UNIQUE(entity_id,code),
    UNIQUE(entity_id,id)
);
CREATE TABLE customer (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES legal_entity(id),
    external_code VARCHAR(40) NOT NULL,
    name VARCHAR(200) NOT NULL,
    tax_identifier VARCHAR(40),
    UNIQUE(entity_id,external_code),
    UNIQUE(entity_id,id)
);
CREATE INDEX ix_customer_entity_name ON customer(entity_id,name);
CREATE TABLE source_application (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES legal_entity(id),
    code VARCHAR(40) NOT NULL,
    name VARCHAR(200) NOT NULL,
    UNIQUE(entity_id,code),
    UNIQUE(entity_id,id)
);
CREATE TABLE product (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES legal_entity(id),
    sku VARCHAR(80) NOT NULL,
    description VARCHAR(500) NOT NULL,
    unit_code VARCHAR(10) NOT NULL,
    UNIQUE(entity_id,sku),
    UNIQUE(entity_id,id)
);
CREATE TABLE audit_log (
    id UUID PRIMARY KEY,
    entity_id UUID REFERENCES legal_entity(id),
    actor_id UUID NOT NULL REFERENCES app_user(id),
    action VARCHAR(80) NOT NULL,
    resource_id UUID NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    result VARCHAR(20) NOT NULL CHECK(result IN ('SUCCESS','DENIED','FAILURE'))
);
CREATE INDEX ix_audit_entity_time ON audit_log(entity_id,occurred_at DESC);
CREATE INDEX ix_audit_actor_time ON audit_log(actor_id,occurred_at DESC);
INSERT INTO role VALUES ('ENTITY_ADMIN'),('FINANCE'),('AUDITOR');
INSERT INTO permission VALUES ('ENTITY_READ'),('ENTITY_WRITE'),('ACCESS_ADMIN');
INSERT INTO role_permission VALUES
('ENTITY_ADMIN','ENTITY_READ'),('ENTITY_ADMIN','ENTITY_WRITE'),('ENTITY_ADMIN','ACCESS_ADMIN'),
('FINANCE','ENTITY_READ'),('FINANCE','ENTITY_WRITE'),('AUDITOR','ENTITY_READ');
-- Ordinary SQL updates/deletes cannot rewrite the audit stream. Deployment must also
-- separate migration ownership from the application's runtime database role.
CREATE FUNCTION reject_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit events are append-only';
END;
$$;
CREATE TRIGGER audit_append_only BEFORE UPDATE OR DELETE ON audit_log
FOR EACH ROW EXECUTE FUNCTION reject_audit_mutation();
