CREATE TABLE simulated_credential (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES legal_entity(id),
    key_reference UUID NOT NULL UNIQUE,
    csr_sha256 CHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE','RETIRED')),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE(entity_id,id)
);
CREATE UNIQUE INDEX one_active_simulated_credential ON simulated_credential(entity_id) WHERE status='ACTIVE';
CREATE TABLE invoice_archive (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    nonce BYTEA NOT NULL,
    ciphertext BYTEA NOT NULL,
    content_sha256 CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE(entity_id,invoice_id),
    FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE TABLE simulated_delivery (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    credential_id UUID NOT NULL,
    mode VARCHAR(12) NOT NULL CHECK (mode IN ('CLEARANCE','REPORTING')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('SIMULATED_PENDING','SIMULATED_UNKNOWN','SIMULATED_ACCEPTED','SIMULATED_REJECTED')),
    simulated_outcome VARCHAR(12) NOT NULL CHECK (simulated_outcome IN ('ACCEPTED','REJECTED')),
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE(entity_id,invoice_id),
    UNIQUE(entity_id,id),
    FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id),
    FOREIGN KEY(entity_id,credential_id) REFERENCES simulated_credential(entity_id,id)
);
CREATE TABLE simulated_delivery_event (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    delivery_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    FOREIGN KEY(entity_id,delivery_id) REFERENCES simulated_delivery(entity_id,id)
);
