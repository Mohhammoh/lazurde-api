package com.lazurde.einvoice.core;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

@Service @Profile("core")
public class DashboardService {
    private final JdbcTemplate db; private final UserRepository users; private final AuditRepository audit;
    private final boolean simulation;
    public DashboardService(JdbcTemplate db,UserRepository users,AuditRepository audit,
        @Value("${lazurde.simulation.enabled:false}") boolean simulation){
        this.db=db;this.users=users;this.audit=audit;this.simulation=simulation;
    }
    private UUID authorize(Jwt jwt,UUID entity,String permission){
        var user=users.findByIssuerAndSubject(jwt.getIssuer().toString(),jwt.getSubject()).filter(u->u.enabled)
            .orElseThrow(()->new AccessDeniedException("Account disabled"));
        if(!user.platformAdmin&&!users.hasPermission(user.id,entity,permission))throw new AccessDeniedException("Entity access denied");
        if(db.queryForObject("select count(*) from legal_entity where id=?",Integer.class,entity)!=1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Entity not found");
        return user.id;
    }
    public record Preferences(@NotNull @Pattern(regexp="en|ar") String language,
        @NotNull @Pattern(regexp="light|dark") String theme,@NotBlank @Size(max=80) String timezone){}
    @Transactional(readOnly=true) public Preferences preferences(Jwt jwt,UUID entity){
        authorize(jwt,entity,"ENTITY_READ");
        return db.query("select language,theme,timezone from dashboard_preferences where entity_id=?",
            (rs,n)->new Preferences(rs.getString(1),rs.getString(2),rs.getString(3)),entity)
            .stream().findFirst().orElse(new Preferences("en","light","Asia/Riyadh"));
    }
    @Transactional public Preferences update(Jwt jwt,UUID entity,Preferences input){
        UUID actor=authorize(jwt,entity,"ACCESS_ADMIN");
        try{ZoneId.of(input.timezone());}catch(DateTimeException e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid timezone");}
        db.update("insert into dashboard_preferences(entity_id,language,theme,timezone) values (?,?,?,?) on conflict(entity_id) do update set language=excluded.language,theme=excluded.theme,timezone=excluded.timezone",
            entity,input.language(),input.theme(),input.timezone());
        audit.save(new AuditLog(entity,actor,"DASHBOARD_SETTINGS_UPDATED",entity));return input;
    }
    public record Integration(boolean simulationEnabled,boolean externalSubmissionsEnabled,String regulatoryStatus){}
    public Integration integration(Jwt jwt,UUID entity){
        authorize(jwt,entity,"ENTITY_READ");return new Integration(simulation,false,"NOT_VALIDATED");
    }
    public record Notification(String code,long count,String environment){}
    public record DeliveryDetail(String mode,String status,String reason,String environment){}
    public DeliveryDetail delivery(Jwt jwt,UUID entity,UUID invoice){
        authorize(jwt,entity,"ENTITY_READ");
        if(db.queryForObject("select count(*) from invoice where entity_id=? and id=?",Integer.class,entity,invoice)!=1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Invoice not found");
        if(!simulation)return new DeliveryDetail(null,null,null,"SIMULATED");
        return db.query("select mode,status from simulated_delivery where entity_id=? and invoice_id=?",
            (rs,n)->new DeliveryDetail(rs.getString(1),rs.getString(2),
                "SIMULATED_REJECTED".equals(rs.getString(2))?"SIMULATED_REJECTION_SCENARIO":null,"SIMULATED"),entity,invoice)
            .stream().findFirst().orElse(new DeliveryDetail(null,null,null,"SIMULATED"));
    }
    public List<Notification> notifications(Jwt jwt,UUID entity){
        authorize(jwt,entity,"ENTITY_READ");
        var result=new ArrayList<Notification>();
        long failed=db.queryForObject("select count(*) from processing_job where entity_id=? and status='DEAD_LETTER'",Long.class,entity);
        long backlog=db.queryForObject("select count(*) from processing_job where entity_id=? and status='PENDING' and created_at<now()-interval '5 minutes'",Long.class,entity);
        if(failed>0)result.add(new Notification("LOCAL_FAILED",failed,"LOCAL"));
        if(backlog>0)result.add(new Notification("LOCAL_BACKLOG",backlog,"LOCAL"));
        if(!simulation)return result;
        long unknown=db.queryForObject("select count(*) from simulated_delivery where entity_id=? and status='SIMULATED_UNKNOWN'",Long.class,entity);
        long expiring=db.queryForObject("select count(*) from simulated_credential where entity_id=? and status='ACTIVE' and expires_at < now()+interval '7 days'",Long.class,entity);
        if(unknown>0)result.add(new Notification("DELIVERY_REQUIRES_RECONCILIATION",unknown,"SIMULATED"));
        if(expiring>0)result.add(new Notification("CREDENTIAL_EXPIRING",expiring,"SIMULATED"));
        return result;
    }
}
