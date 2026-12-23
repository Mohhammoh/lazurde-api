package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;
import static com.lazurde.einvoice.core.CoreDtos.*;

@Service @Profile("core") @Transactional(readOnly=true)
public class CoreService {
    private final OrganizationRepository organizations;
    private final LegalEntityRepository entities;
    private final UserRepository users;
    private final BranchRepository branches;
    private final CustomerRepository customers;
    private final AuditRepository audits;
    private final JdbcTemplate jdbc;
    public CoreService(OrganizationRepository o,LegalEntityRepository e,UserRepository u,BranchRepository b,CustomerRepository c,AuditRepository a,JdbcTemplate j){organizations=o;entities=e;users=u;branches=b;customers=c;audits=a;jdbc=j;}
    private AppUser actor(Jwt jwt){return users.findByIssuerAndSubject(jwt.getIssuer().toString(),jwt.getSubject()).filter(u->u.enabled).orElseThrow(()->new AccessDeniedException("Account has no active access grant"));}
    private AppUser platformAdmin(Jwt jwt){var u=actor(jwt);if(!u.platformAdmin)throw new AccessDeniedException("Platform administrator required");return u;}
    private AppUser authorize(Jwt jwt,UUID entity,String permission){var u=actor(jwt);if(!u.platformAdmin&&!users.hasPermission(u.id,entity,permission))throw new AccessDeniedException("Entity access denied");if(!entities.existsById(entity))throw missing();return u;}
    private static ResponseStatusException missing(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Resource not found");}
    private static Pageable page(int page,int size){if(page<0||size<1||size>100)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Page must be >=0; size must be 1..100");return PageRequest.of(page,size,Sort.by("id"));}
    private void audit(UUID entity,AppUser actor,String action,UUID resource){audits.save(new AuditLog(entity,actor.id,action,resource));}
    private static EntityView entityView(LegalEntity e){return new EntityView(e.id,e.organizationId,e.code,e.name,e.country,e.taxIdentifier);}
    private static BranchView branchView(Branch b){return new BranchView(b.id,b.entityId,b.code,b.name);}
    private static CustomerView customerView(Customer c){return new CustomerView(c.id,c.entityId,c.externalCode,c.name,c.taxIdentifier);}
    private static SourceApplicationView sourceApplicationView(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new SourceApplicationView(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getString(3),rs.getString(4));
    }
    public MeView me(Jwt jwt){var u=actor(jwt);return new MeView(u.subject,u.displayName,u.platformAdmin,visibleEntities(u));}
    private List<EntityView> visibleEntities(AppUser u){return (u.platformAdmin?entities.findAll(Sort.by("name")):entities.visibleTo(u.id)).stream().map(CoreService::entityView).toList();}
    public List<EntityView> listEntities(Jwt jwt){return visibleEntities(actor(jwt));}
    public EntityView getEntity(Jwt jwt,UUID id){authorize(jwt,id,"ENTITY_READ");return entityView(entities.findById(id).orElseThrow(CoreService::missing));}
    public List<OrganizationView> listOrganizations(Jwt jwt){platformAdmin(jwt);return organizations.findAll(Sort.by("name")).stream().map(o->new OrganizationView(o.id,o.code,o.name)).toList();}
    @Transactional public OrganizationView createOrganization(Jwt jwt,OrganizationInput input){var actor=platformAdmin(jwt);var o=organizations.save(new Organization(input.code(),input.name().strip()));audit(null,actor,"ORGANIZATION_CREATED",o.id);return new OrganizationView(o.id,o.code,o.name);}
    @Transactional public EntityView createEntity(Jwt jwt,EntityInput input){var actor=platformAdmin(jwt);if(!organizations.existsById(input.organizationId()))throw missing();var e=entities.save(new LegalEntity(input.organizationId(),input.code(),input.name().strip(),input.country(),input.taxIdentifier()));audit(e.id,actor,"ENTITY_CREATED",e.id);return entityView(e);}
    @Transactional public EntityView updateEntity(Jwt jwt,UUID id,EntityInput input){var actor=authorize(jwt,id,"ENTITY_WRITE");var e=entities.findById(id).orElseThrow(CoreService::missing);if(!e.organizationId.equals(input.organizationId()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Organization cannot be changed");e.code=input.code();e.name=input.name().strip();e.country=input.country();e.taxIdentifier=input.taxIdentifier();audit(id,actor,"ENTITY_UPDATED",id);return entityView(e);}
    public PageView<BranchView> branches(Jwt jwt,UUID entity,int page,int size,String query){authorize(jwt,entity,"ENTITY_READ");var result=branches.findByEntityIdAndNameContainingIgnoreCase(entity,query.strip(),page(page,size));return new PageView<>(result.map(CoreService::branchView).getContent(),page,size,result.getTotalElements());}
    @Transactional public BranchView createBranch(Jwt jwt,UUID entity,BranchInput input){var actor=authorize(jwt,entity,"ENTITY_WRITE");var b=branches.save(new Branch(entity,input.code(),input.name().strip()));audit(entity,actor,"BRANCH_CREATED",b.id);return branchView(b);}
    @Transactional public BranchView updateBranch(Jwt jwt,UUID entity,UUID id,BranchInput input){var actor=authorize(jwt,entity,"ENTITY_WRITE");var b=branches.findByIdAndEntityId(id,entity).orElseThrow(CoreService::missing);b.code=input.code();b.name=input.name().strip();audit(entity,actor,"BRANCH_UPDATED",id);return branchView(b);}
    public PageView<CustomerView> customers(Jwt jwt,UUID entity,int page,int size,String query){authorize(jwt,entity,"ENTITY_READ");var result=customers.findByEntityIdAndNameContainingIgnoreCase(entity,query.strip(),page(page,size));return new PageView<>(result.map(CoreService::customerView).getContent(),page,size,result.getTotalElements());}
    @Transactional public CustomerView createCustomer(Jwt jwt,UUID entity,CustomerInput input){var actor=authorize(jwt,entity,"ENTITY_WRITE");var c=customers.save(new Customer(entity,input.externalCode(),input.name().strip(),input.taxIdentifier()));audit(entity,actor,"CUSTOMER_CREATED",c.id);return customerView(c);}
    @Transactional public CustomerView updateCustomer(Jwt jwt,UUID entity,UUID id,CustomerInput input){var actor=authorize(jwt,entity,"ENTITY_WRITE");var c=customers.findByIdAndEntityId(id,entity).orElseThrow(CoreService::missing);c.externalCode=input.externalCode();c.name=input.name().strip();c.taxIdentifier=input.taxIdentifier();audit(entity,actor,"CUSTOMER_UPDATED",id);return customerView(c);}
    public List<SourceApplicationView> sourceApplications(Jwt jwt,UUID entity){authorize(jwt,entity,"ENTITY_READ");return jdbc.query("select id,entity_id,code,name from source_application where entity_id=? order by code",(rs,n)->sourceApplicationView(rs),entity);}
    @Transactional public SourceApplicationView createSourceApplication(Jwt jwt,UUID entity,SourceApplicationInput input){
        var actor=authorize(jwt,entity,"ENTITY_WRITE");var id=UUID.randomUUID();
        jdbc.update("insert into source_application(id,entity_id,code,name) values (?,?,?,?)",id,entity,input.code(),input.name().strip());
        audit(entity,actor,"SOURCE_APPLICATION_CREATED",id);
        return new SourceApplicationView(id,entity,input.code(),input.name().strip());
    }
    public List<MemberView> members(Jwt jwt,UUID entity){authorize(jwt,entity,"ACCESS_ADMIN");return jdbc.query("select u.id,u.subject,u.display_name,m.role_code from membership m join app_user u on u.id=m.user_id where m.entity_id=? order by u.display_name,m.role_code",(rs,n)->new MemberView(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4)),entity);}
    @Transactional public MemberView grant(Jwt jwt,UUID entity,MemberInput input){var actor=authorize(jwt,entity,"ACCESS_ADMIN");var u=users.findByIssuerAndSubject(jwt.getIssuer().toString(),input.subject()).orElseGet(()->users.saveAndFlush(new AppUser(jwt.getIssuer().toString(),input.subject(),input.displayName().strip())));jdbc.update("insert into membership(user_id,entity_id,role_code) values (?,?,?) on conflict do nothing",u.id,entity,input.role());audit(entity,actor,"MEMBERSHIP_GRANTED",u.id);return new MemberView(u.id,u.subject,u.displayName,input.role());}
    @Transactional public void revoke(Jwt jwt,UUID entity,UUID user,String role){var actor=authorize(jwt,entity,"ACCESS_ADMIN");if(actor.id.equals(user))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Self-revocation requires another administrator");int changed=jdbc.update("delete from membership where user_id=? and entity_id=? and role_code=?",user,entity,role);if(changed==0)throw missing();audit(entity,actor,"MEMBERSHIP_REVOKED",user);}
    public PageView<AuditView> audit(Jwt jwt,UUID entity,int page,int size,java.time.LocalDate from,java.time.LocalDate to){
        authorize(jwt,entity,"ENTITY_READ");page(page,size);
        if(from.isAfter(to))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid date range");
        var start=from.atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        var end=to.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        var startTimestamp=java.sql.Timestamp.from(start);var endTimestamp=java.sql.Timestamp.from(end);
        var total=jdbc.queryForObject("select count(*) from audit_log where entity_id=? and occurred_at>=? and occurred_at<?",Long.class,entity,startTimestamp,endTimestamp);
        var rows=jdbc.query("""
            select a.id,a.actor_id,u.display_name,a.action,a.resource_id,a.occurred_at,a.result
            from audit_log a join app_user u on u.id=a.actor_id
            where a.entity_id=? and a.occurred_at>=? and a.occurred_at<?
            order by a.occurred_at desc,a.id desc limit ? offset ?
            """,(rs,n)->new AuditView(rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getString(3),rs.getString(4),
                rs.getObject(5,UUID.class),rs.getTimestamp(6).toInstant(),rs.getString(7)),entity,startTimestamp,endTimestamp,size,(long)page*size);
        return new PageView<>(rows,page,size,total);}
}
