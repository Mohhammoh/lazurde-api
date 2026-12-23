package com.lazurde.einvoice.core;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;

@Service @Profile("core") @ConditionalOnProperty(name="lazurde.simulation.enabled",havingValue="true")
public class SimulatedAuthorityService {
    private final JdbcTemplate db;
    private final UserRepository users;
    private final AuditRepository audit;
    private final LocalSimulationVault vault;
    public SimulatedAuthorityService(JdbcTemplate db,UserRepository users,AuditRepository audit,LocalSimulationVault vault){
        this.db=db;this.users=users;this.audit=audit;this.vault=vault;
    }
    private UUID authorize(Jwt jwt,UUID entity,String permission){
        var user=users.findByIssuerAndSubject(jwt.getIssuer().toString(),jwt.getSubject())
            .filter(u->u.enabled).orElseThrow(()->new AccessDeniedException("Account disabled"));
        if(!user.platformAdmin&&!users.hasPermission(user.id,entity,permission))throw new AccessDeniedException("Entity access denied");
        if(db.queryForObject("select count(*) from legal_entity where id=?",Integer.class,entity)!=1)throw missing();
        return user.id;
    }
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Resource not found");}
    private static ResponseStatusException conflict(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private void event(UUID entity,UUID actor,String action,UUID resource){audit.save(new AuditLog(entity,actor,action,resource));}
    private void invoice(UUID entity,UUID invoice){
        if(db.queryForObject("select count(*) from invoice where entity_id=? and id=?",Integer.class,entity,invoice)!=1)throw missing();
    }
    public record Credential(UUID id,String status,Instant expiresAt,boolean expiringSoon,String environment){}
    public record Delivery(UUID id,UUID invoiceId,String mode,String status,String environment){}
    @Transactional public Credential renew(Jwt jwt,UUID entity){
        UUID actor=authorize(jwt,entity,"ACCESS_ADMIN");
        db.queryForObject("select id from legal_entity where id=? for update",UUID.class,entity);
        var generated=vault.generate(entity);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
            @Override public void afterCompletion(int status){
                if(status!=STATUS_COMMITTED)vault.discard(generated.reference());
            }
        });
        db.update("update simulated_credential set status='RETIRED' where entity_id=? and status='ACTIVE'",entity);
        UUID id=UUID.randomUUID();
        db.update("insert into simulated_credential(id,entity_id,key_reference,csr_sha256,status,expires_at,created_at) values (?,?,?,?,'ACTIVE',?,?)",
            id,entity,generated.reference(),generated.csrHash(),Timestamp.from(generated.expiresAt()),Timestamp.from(Instant.now()));
        event(entity,actor,"SIMULATED_CREDENTIAL_ISSUED",id);
        return credential(jwt,entity);
    }
    @Transactional(readOnly=true) public Credential credential(Jwt jwt,UUID entity){
        authorize(jwt,entity,"ENTITY_READ");
        return db.query("select id,status,expires_at from simulated_credential where entity_id=? and status='ACTIVE'",
            (rs,n)->{Instant expiry=rs.getTimestamp(3).toInstant();return new Credential(rs.getObject(1,UUID.class),rs.getString(2),expiry,
                expiry.isBefore(Instant.now().plus(Duration.ofDays(7))),"SIMULATED");},entity).stream().findFirst().orElseThrow(SimulatedAuthorityService::missing);
    }
    @Transactional(readOnly=true) public byte[] csr(Jwt jwt,UUID entity){
        authorize(jwt,entity,"ACCESS_ADMIN");
        UUID reference=db.query("select key_reference from simulated_credential where entity_id=? and status='ACTIVE'",
            (rs,n)->rs.getObject(1,UUID.class),entity).stream().findFirst().orElseThrow(SimulatedAuthorityService::missing);
        return vault.readCsr(reference);
    }
    private static org.w3c.dom.Element child(org.w3c.dom.Element parent,String namespace,String name){
        org.w3c.dom.Element result=null;
        for(var node=parent.getFirstChild();node!=null;node=node.getNextSibling()){
            if(node instanceof org.w3c.dom.Element element && name.equals(element.getLocalName()) && namespace.equals(element.getNamespaceURI())){
                if(result!=null)throw new IllegalArgumentException();
                result=element;
            }
        }
        return Objects.requireNonNull(result);
    }
    @Transactional public UUID archive(Jwt jwt,UUID entity,UUID invoice,String xml){
        UUID actor=authorize(jwt,entity,"ENTITY_WRITE");invoice(entity,invoice);
        byte[] bytes=xml.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>2_000_000||bytes.length==0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid archive size");
        var expected=db.queryForMap("select source_number,currency,grand_total from invoice where entity_id=? and id=?",entity,invoice);
        try{
            var factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            var builder=factory.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler(){
                @Override public void fatalError(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException {throw e;}
                @Override public void error(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException {throw e;}
            });
            var root=builder.parse(new ByteArrayInputStream(bytes)).getDocumentElement();
            if(!"Invoice".equals(root.getLocalName())||!"urn:oasis:names:specification:ubl:schema:xsd:Invoice-2".equals(root.getNamespaceURI()))
                throw new IllegalArgumentException();
            String basic="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";
            String aggregate="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
            var amount=child(child(root,aggregate,"LegalMonetaryTotal"),basic,"PayableAmount");
            if(!expected.get("source_number").equals(child(root,basic,"ID").getTextContent())
                ||!expected.get("currency").equals(amount.getAttribute("currencyID"))
                ||new java.math.BigDecimal(amount.getTextContent()).compareTo((java.math.BigDecimal)expected.get("grand_total"))!=0)
                throw new IllegalArgumentException();
        }catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expected matching UBL invoice XML");}
        String hash=LocalSimulationVault.sha256(bytes);
        db.queryForObject("select id from invoice where entity_id=? and id=? for update",UUID.class,entity,invoice);
        var existing=db.query("select id,content_sha256 from invoice_archive where entity_id=? and invoice_id=?",
            (rs,n)->Map.entry(rs.getObject(1,UUID.class),rs.getString(2).trim()),entity,invoice);
        if(!existing.isEmpty()){
            if(!existing.get(0).getValue().equals(hash))throw conflict("Archive already exists with different content");
            return existing.get(0).getKey();
        }
        var sealed=vault.seal(entity,invoice,bytes);UUID id=UUID.randomUUID();
        db.update("insert into invoice_archive(id,entity_id,invoice_id,nonce,ciphertext,content_sha256,created_at) values (?,?,?,?,?,?,?)",
            id,entity,invoice,sealed.nonce(),sealed.ciphertext(),hash,Timestamp.from(Instant.now()));
        event(entity,actor,"SIMULATED_ARCHIVE_CREATED",id);return id;
    }
    @Transactional(readOnly=true) public byte[] download(Jwt jwt,UUID entity,UUID invoice){
        authorize(jwt,entity,"ENTITY_READ");
        return db.query("select nonce,ciphertext from invoice_archive where entity_id=? and invoice_id=?",
            (rs,n)->vault.open(entity,invoice,rs.getBytes(1),rs.getBytes(2)),entity,invoice).stream().findFirst().orElseThrow(SimulatedAuthorityService::missing);
    }
    private void deliveryEvent(UUID entity,UUID delivery,String status){
        db.update("insert into simulated_delivery_event(id,entity_id,delivery_id,status,occurred_at) values (?,?,?,?,?)",
            UUID.randomUUID(),entity,delivery,status,Timestamp.from(Instant.now()));
    }
    private Delivery find(UUID entity,UUID invoice){
        return db.query("select id,invoice_id,mode,status from simulated_delivery where entity_id=? and invoice_id=?",
            (rs,n)->new Delivery(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getString(3),rs.getString(4),"SIMULATED"),entity,invoice)
            .stream().findFirst().orElseThrow(SimulatedAuthorityService::missing);
    }
    @Transactional public Delivery submit(Jwt jwt,UUID entity,UUID invoice,String mode,String scenario){
        UUID actor=authorize(jwt,entity,"ENTITY_WRITE");
        if(!Set.of("CLEARANCE","REPORTING").contains(mode)||!Set.of("ACCEPT","REJECT","TIMEOUT").contains(scenario))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid simulation scenario");
        invoice(entity,invoice);
        db.queryForObject("select id from invoice where entity_id=? and id=? for update",UUID.class,entity,invoice);
        var existing=db.queryForObject("select count(*) from simulated_delivery where entity_id=? and invoice_id=?",Integer.class,entity,invoice);
        if(existing>0){var prior=find(entity,invoice);if(!prior.mode().equals(mode))throw conflict("Delivery mode differs");return prior;}
        if(db.queryForObject("select count(*) from invoice_archive where entity_id=? and invoice_id=?",Integer.class,entity,invoice)!=1)
            throw conflict("Archive required before simulated delivery");
        var credential=credential(jwt,entity);
        if(!credential.expiresAt().isAfter(Instant.now()))throw conflict("Simulated credential expired");
        UUID id=UUID.randomUUID();String outcome=scenario.equals("REJECT")?"REJECTED":"ACCEPTED";
        String status=scenario.equals("TIMEOUT")?"SIMULATED_UNKNOWN":"SIMULATED_"+outcome;
        db.update("insert into simulated_delivery(id,entity_id,invoice_id,credential_id,mode,status,simulated_outcome,created_at) values (?,?,?,?,?,?,?,?)",
            id,entity,invoice,credential.id(),mode,status,outcome,Timestamp.from(Instant.now()));
        deliveryEvent(entity,id,"SIMULATED_PENDING");deliveryEvent(entity,id,status);
        event(entity,actor,"SIMULATED_DELIVERY_CREATED",id);return find(entity,invoice);
    }
    @Transactional public Delivery reconcile(Jwt jwt,UUID entity,UUID invoice){
        UUID actor=authorize(jwt,entity,"ENTITY_WRITE");
        db.queryForObject("select id from invoice where entity_id=? and id=? for update",UUID.class,entity,invoice);
        var delivery=find(entity,invoice);
        if(delivery.status().equals("SIMULATED_UNKNOWN")){
            String outcome=db.queryForObject("select simulated_outcome from simulated_delivery where entity_id=? and id=?",String.class,entity,delivery.id());
            String status="SIMULATED_"+outcome;
            db.update("update simulated_delivery set status=? where entity_id=? and id=?",status,entity,delivery.id());
            deliveryEvent(entity,delivery.id(),status);event(entity,actor,"SIMULATED_DELIVERY_RECONCILED",delivery.id());
        }
        return find(entity,invoice);
    }
    @Transactional(readOnly=true) public Delivery status(Jwt jwt,UUID entity,UUID invoice){
        authorize(jwt,entity,"ENTITY_READ");return find(entity,invoice);
    }
    public record Event(String status,Instant occurredAt){}
    @Transactional(readOnly=true) public List<Event> history(Jwt jwt,UUID entity,UUID invoice){
        authorize(jwt,entity,"ENTITY_READ");var delivery=find(entity,invoice);
        return db.query("select status,occurred_at from simulated_delivery_event where entity_id=? and delivery_id=? order by occurred_at,id",
            (rs,n)->new Event(rs.getString(1),rs.getTimestamp(2).toInstant()),entity,delivery.id());
    }
}
