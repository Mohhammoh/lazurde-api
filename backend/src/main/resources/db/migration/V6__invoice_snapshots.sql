CREATE TABLE invoice_snapshot (
 invoice_id uuid PRIMARY KEY, entity_id uuid NOT NULL,
 issuer jsonb NOT NULL, buyer jsonb NOT NULL, branch jsonb NOT NULL, note_reason varchar(500),
 FOREIGN KEY(entity_id,invoice_id) REFERENCES invoice(entity_id,id)
);
CREATE TRIGGER snapshot_immutable BEFORE UPDATE OR DELETE ON invoice_snapshot
 FOR EACH ROW EXECUTE FUNCTION reject_audit_mutation();
ALTER TABLE local_document_chain ALTER COLUMN previous_hash TYPE varchar(88);
ALTER TABLE local_document_identity ALTER COLUMN previous_hash TYPE varchar(88);
