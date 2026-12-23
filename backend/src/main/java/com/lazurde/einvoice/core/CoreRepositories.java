package com.lazurde.einvoice.core;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

interface OrganizationRepository extends JpaRepository<Organization,UUID> {}
interface LegalEntityRepository extends JpaRepository<LegalEntity,UUID> {
    @Query(value="select distinct e.* from legal_entity e join membership m on m.entity_id=e.id where m.user_id=:user order by e.name",nativeQuery=true)
    List<LegalEntity> visibleTo(@Param("user") UUID user);
}
interface UserRepository extends JpaRepository<AppUser,UUID> {
    Optional<AppUser> findByIssuerAndSubject(String issuer,String subject);
    @Query(value="select count(*) > 0 from membership m join role_permission rp on rp.role_code=m.role_code where m.user_id=:user and m.entity_id=:entity and rp.permission_code=:permission",nativeQuery=true)
    boolean hasPermission(@Param("user") UUID user,@Param("entity") UUID entity,@Param("permission") String permission);
}
interface BranchRepository extends JpaRepository<Branch,UUID> {
    Page<Branch> findByEntityIdAndNameContainingIgnoreCase(UUID entityId,String query,Pageable page);
    Optional<Branch> findByIdAndEntityId(UUID id,UUID entityId);
}
interface CustomerRepository extends JpaRepository<Customer,UUID> {
    Page<Customer> findByEntityIdAndNameContainingIgnoreCase(UUID entityId,String query,Pageable page);
    Optional<Customer> findByIdAndEntityId(UUID id,UUID entityId);
}
interface AuditRepository extends JpaRepository<AuditLog,UUID> {
    Page<AuditLog> findByEntityIdAndOccurredAtGreaterThanEqualAndOccurredAtLessThan(UUID entityId,java.time.Instant from,java.time.Instant to,Pageable page);
}
