CREATE TABLE local_document_chain (
    entity_id UUID NOT NULL REFERENCES legal_entity(id),
    device_id UUID NOT NULL,
    next_counter BIGINT NOT NULL CHECK (next_counter > 0),
    previous_hash VARCHAR(44) NOT NULL,
    pending_invoice_id UUID,
    PRIMARY KEY(entity_id,device_id),
    FOREIGN KEY(entity_id,pending_invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE TABLE local_document_identity (
    entity_id UUID NOT NULL,
    device_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    document_uuid UUID NOT NULL UNIQUE,
    counter BIGINT NOT NULL CHECK(counter > 0),
    previous_hash VARCHAR(44) NOT NULL,
    document_hash VARCHAR(44),
    PRIMARY KEY(entity_id,invoice_id),
    UNIQUE(entity_id,device_id,counter),
    FOREIGN KEY(entity_id,device_id) REFERENCES local_document_chain(entity_id,device_id),
    FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE TABLE local_sdk_report (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    sdk_version VARCHAR(40) NOT NULL,
    sdk_sha256 CHAR(64) NOT NULL,
    xml_sha256 CHAR(64) NOT NULL,
    assessment VARCHAR(32) NOT NULL CHECK(assessment IN ('LOCAL_SDK_PASSED','LOCAL_SDK_NOT_PASSED')),
    checked_at TIMESTAMPTZ NOT NULL,
    FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id)
);
