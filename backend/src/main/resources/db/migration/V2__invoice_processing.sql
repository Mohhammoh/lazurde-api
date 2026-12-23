CREATE TABLE invoice (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL REFERENCES legal_entity(id),
    branch_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    document_type VARCHAR(20) NOT NULL CHECK (document_type IN ('INVOICE','CREDIT_NOTE','DEBIT_NOTE')),
    direction VARCHAR(10) NOT NULL CHECK (direction IN ('OUTBOUND','INBOUND')),
    source_system VARCHAR(80) NOT NULL,
    source_number VARCHAR(80) NOT NULL,
    idempotency_key VARCHAR(160) NOT NULL,
    payload_digest CHAR(64) NOT NULL,
    original_invoice_id UUID,
    issue_time TIMESTAMPTZ NOT NULL,
    currency CHAR(3) NOT NULL,
    subtotal NUMERIC(19,2) NOT NULL,
    tax_total NUMERIC(19,2) NOT NULL,
    grand_total NUMERIC(19,2) NOT NULL,
    validation_status VARCHAR(20) NOT NULL CHECK (validation_status IN ('ACCEPTED','REJECTED')),
    regulatory_status VARCHAR(20) NOT NULL DEFAULT 'NOT_VALIDATED' CHECK (regulatory_status = 'NOT_VALIDATED'),
    created_by UUID NOT NULL REFERENCES app_user(id),
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE(entity_id,source_system,source_number),
    UNIQUE(entity_id,idempotency_key),
    UNIQUE(entity_id,id),
    FOREIGN KEY(entity_id,branch_id) REFERENCES branch(entity_id,id),
    FOREIGN KEY(entity_id,customer_id) REFERENCES customer(entity_id,id),
    FOREIGN KEY(entity_id,original_invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE INDEX ix_invoice_entity_created ON invoice(entity_id,created_at DESC);
CREATE INDEX ix_invoice_entity_status ON invoice(entity_id,validation_status,created_at DESC);
CREATE TABLE invoice_item (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    line_number INTEGER NOT NULL,
    description VARCHAR(500) NOT NULL,
    quantity NUMERIC(19,6) NOT NULL CHECK(quantity > 0),
    unit_code VARCHAR(10) NOT NULL,
    unit_price NUMERIC(19,6) NOT NULL CHECK(unit_price >= 0),
    discount NUMERIC(19,6) NOT NULL CHECK(discount >= 0),
    tax_category VARCHAR(4) NOT NULL CHECK(tax_category IN ('S','Z','E','O')),
    tax_rate NUMERIC(7,4) NOT NULL CHECK(tax_rate >= 0 AND tax_rate <= 100),
    net_amount NUMERIC(19,2) NOT NULL,
    tax_amount NUMERIC(19,2) NOT NULL,
    gross_amount NUMERIC(19,2) NOT NULL,
    UNIQUE(invoice_id,line_number),
    FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE INDEX ix_invoice_item_invoice ON invoice_item(invoice_id,line_number);
CREATE TABLE invoice_tax (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    tax_category VARCHAR(4) NOT NULL,
    tax_rate NUMERIC(7,4) NOT NULL,
    taxable_amount NUMERIC(19,2) NOT NULL,
    tax_amount NUMERIC(19,2) NOT NULL,
    UNIQUE(invoice_id,tax_category,tax_rate),
    FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE TABLE processing_job (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    invoice_id UUID NOT NULL,
    job_type VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK(status IN ('PENDING','PROCESSING','COMPLETED','DEAD_LETTER')),
    available_at TIMESTAMPTZ NOT NULL,
    lease_until TIMESTAMPTZ,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE(invoice_id,job_type),
    FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE INDEX ix_job_ready ON processing_job(status,available_at,lease_until);
CREATE TABLE retry_attempt (
    id UUID PRIMARY KEY,
    job_id UUID NOT NULL REFERENCES processing_job(id),
    attempt_number INTEGER NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ,
    outcome VARCHAR(20) NOT NULL,
    error_message VARCHAR(500),
    UNIQUE(job_id,attempt_number)
);
