package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Base64;
import java.util.UUID;

/** Internal local processing only. A device chain must be explicitly initialized. */
@Service @Profile("core")
public class LocalDocumentChain {
    private final JdbcTemplate db;
    public LocalDocumentChain(JdbcTemplate db){this.db=db;}
    public record Reservation(UUID uuid,long counter,String previousHash) {}
    private static void hash(String value){
        try {var bytes=Base64.getDecoder().decode(value);
            if(bytes.length!=32 && !(bytes.length==64 && new String(bytes,java.nio.charset.StandardCharsets.US_ASCII).matches("[0-9a-f]{64}")))throw new IllegalArgumentException();}
        catch(RuntimeException e){throw new IllegalArgumentException("Expected a base64 SHA-256 hash");}
    }
    @Transactional public void initialize(UUID entity,UUID device,String initialHash){
        hash(initialHash);
        db.update("insert into local_document_chain(entity_id,device_id,next_counter,previous_hash) values (?,?,1,?)",entity,device,initialHash);
    }
    @Transactional public Reservation reserve(UUID entity,UUID device,UUID invoice){
        var row=db.queryForMap("select next_counter,previous_hash,pending_invoice_id from local_document_chain where entity_id=? and device_id=? for update",entity,device);
        var existing=db.query("select document_uuid,counter,previous_hash from local_document_identity where entity_id=? and device_id=? and invoice_id=?",
            (rs,n)->new Reservation(rs.getObject(1,UUID.class),rs.getLong(2),rs.getString(3)),entity,device,invoice);
        if(!existing.isEmpty())return existing.get(0);
        if(row.get("pending_invoice_id")!=null)throw new IllegalStateException("Previous document is pending");
        var id=UUID.randomUUID();long counter=((Number)row.get("next_counter")).longValue();String previous=(String)row.get("previous_hash");
        db.update("insert into local_document_identity(entity_id,device_id,invoice_id,document_uuid,counter,previous_hash) values (?,?,?,?,?,?)",entity,device,invoice,id,counter,previous);
        db.update("update local_document_chain set pending_invoice_id=? where entity_id=? and device_id=?",invoice,entity,device);
        return new Reservation(id,counter,previous);
    }
    @Transactional public void complete(UUID entity,UUID device,UUID invoice,String sdkHash){
        hash(sdkHash);
        var row=db.queryForMap("select next_counter,pending_invoice_id from local_document_chain where entity_id=? and device_id=? for update",entity,device);
        if(!invoice.equals(row.get("pending_invoice_id")))throw new IllegalStateException("Document is not pending");
        db.update("update local_document_identity set document_hash=? where entity_id=? and device_id=? and invoice_id=?",sdkHash,entity,device,invoice);
        db.update("update local_document_chain set previous_hash=?,next_counter=next_counter+1,pending_invoice_id=null where entity_id=? and device_id=?",sdkHash,entity,device);
    }
}
