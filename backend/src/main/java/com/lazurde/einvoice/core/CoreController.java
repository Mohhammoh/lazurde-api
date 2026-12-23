package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import java.util.*;
import static com.lazurde.einvoice.core.CoreDtos.*;

@RestController @Profile("core") @RequestMapping("/api/v1")
public class CoreController {
    private final CoreService service;
    public CoreController(CoreService service){this.service=service;}
    @Operation(summary="Get current user and authorized entity scope") @GetMapping("/me")
    public MeView me(@AuthenticationPrincipal Jwt jwt){return service.me(jwt);}
    @Operation(summary="List organizations; platform administrator only") @GetMapping("/organizations")
    public List<OrganizationView> organizations(@AuthenticationPrincipal Jwt jwt){return service.listOrganizations(jwt);}
    @Operation(summary="Create organization; platform administrator only") @PostMapping("/organizations") @ResponseStatus(HttpStatus.CREATED)
    public OrganizationView organization(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody OrganizationInput input){return service.createOrganization(jwt,input);}
    @Operation(summary="List only authorized legal entities") @GetMapping("/legal-entities")
    public List<EntityView> entities(@AuthenticationPrincipal Jwt jwt){return service.listEntities(jwt);}
    @Operation(summary="Get an authorized legal entity") @GetMapping("/legal-entities/{entity}")
    public EntityView entity(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.getEntity(jwt,entity);}
    @Operation(summary="Create legal entity; platform administrator only") @PostMapping("/legal-entities") @ResponseStatus(HttpStatus.CREATED)
    public EntityView createEntity(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody EntityInput input){return service.createEntity(jwt,input);}
    @Operation(summary="Update a legal entity without changing organization") @PutMapping("/legal-entities/{entity}")
    public EntityView updateEntity(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@Valid @RequestBody EntityInput input){return service.updateEntity(jwt,entity,input);}
    @Operation(summary="Page branches within an authorized entity") @GetMapping("/legal-entities/{entity}/branches")
    public PageView<BranchView> branches(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="") String query){return service.branches(jwt,entity,page,size,query);}
    @Operation(summary="Create branch within an authorized entity") @PostMapping("/legal-entities/{entity}/branches") @ResponseStatus(HttpStatus.CREATED)
    public BranchView branch(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@Valid @RequestBody BranchInput input){return service.createBranch(jwt,entity,input);}
    @Operation(summary="Update branch; branch must belong to path entity") @PutMapping("/legal-entities/{entity}/branches/{id}")
    public BranchView branch(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID id,@Valid @RequestBody BranchInput input){return service.updateBranch(jwt,entity,id,input);}
    @Operation(summary="Page customers within an authorized entity") @GetMapping("/legal-entities/{entity}/customers")
    public PageView<CustomerView> customers(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="") String query){return service.customers(jwt,entity,page,size,query);}
    @Operation(summary="Create customer within an authorized entity") @PostMapping("/legal-entities/{entity}/customers") @ResponseStatus(HttpStatus.CREATED)
    public CustomerView customer(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@Valid @RequestBody CustomerInput input){return service.createCustomer(jwt,entity,input);}
    @Operation(summary="Update customer; customer must belong to path entity") @PutMapping("/legal-entities/{entity}/customers/{id}")
    public CustomerView customer(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID id,@Valid @RequestBody CustomerInput input){return service.updateCustomer(jwt,entity,id,input);}
    @Operation(summary="List registered ERP/POS source applications") @GetMapping("/legal-entities/{entity}/source-applications")
    public List<SourceApplicationView> sourceApplications(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.sourceApplications(jwt,entity);}
    @Operation(summary="Register an ERP/POS source application") @PostMapping("/legal-entities/{entity}/source-applications") @ResponseStatus(HttpStatus.CREATED)
    public SourceApplicationView sourceApplication(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@Valid @RequestBody SourceApplicationInput input){return service.createSourceApplication(jwt,entity,input);}
    @Operation(summary="List entity membership grants; access administrator only") @GetMapping("/legal-entities/{entity}/members")
    public List<MemberView> members(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity){return service.members(jwt,entity);}
    @Operation(summary="Grant an entity role to a subject in the current issuer") @PostMapping("/legal-entities/{entity}/members") @ResponseStatus(HttpStatus.CREATED)
    public MemberView member(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@Valid @RequestBody MemberInput input){return service.grant(jwt,entity,input);}
    @Operation(summary="Revoke an entity role; self-revocation is blocked") @DeleteMapping("/legal-entities/{entity}/members/{user}/{role}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@PathVariable UUID user,@PathVariable String role){service.revoke(jwt,entity,user,role);}
    @Operation(summary="Page audit events within an authorized entity") @GetMapping("/legal-entities/{entity}/audit-events")
    public PageView<AuditView> audit(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID entity,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,
        @RequestParam(defaultValue="1970-01-01") java.time.LocalDate from,
        @RequestParam(defaultValue="9998-12-31") java.time.LocalDate to){return service.audit(jwt,entity,page,size,from,to);}
}
