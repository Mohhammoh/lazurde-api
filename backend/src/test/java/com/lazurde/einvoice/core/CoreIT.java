package com.lazurde.einvoice.core;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.*;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("core")
@Testcontainers @Import(CoreIT.TokenConfig.class)
class CoreIT {
    @Container static PostgreSQLContainer<?> postgres=new PostgreSQLContainer<>("postgres:17-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){r.add("spring.datasource.url",postgres::getJdbcUrl);r.add("spring.datasource.username",postgres::getUsername);r.add("spring.datasource.password",postgres::getPassword);}
    @TestConfiguration static class TokenConfig {
        @Bean @Primary JwtDecoder testDecoder() throws Exception {var decoder=NimbusJwtDecoder.withPublicKey(TestTokens.KEY.toRSAPublicKey()).build();decoder.setJwtValidator(JwtPolicy.validator(TestTokens.ISSUER,"lazurde-api"));return decoder;}
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    UUID org,a,b,admin,reader;
    String bearer(String subject){return "Bearer "+TestTokens.token(subject);}
    @BeforeEach void seed(){
        jdbc.execute("TRUNCATE audit_log,membership,branch,customer,source_application,product,legal_entity,organization,app_user CASCADE");
        org=UUID.randomUUID();a=UUID.randomUUID();b=UUID.randomUUID();admin=UUID.randomUUID();reader=UUID.randomUUID();
        jdbc.update("insert into organization values (?,?,?)",org,"SYNTH","Synthetic Group");
        jdbc.update("insert into legal_entity(id,organization_id,code,name,country) values (?,?,?,?,?)",a,org,"SA-A","Synthetic A","SA");
        jdbc.update("insert into legal_entity(id,organization_id,code,name,country) values (?,?,?,?,?)",b,org,"AE-B","Synthetic B","AE");
        jdbc.update("insert into app_user(id,issuer,subject,display_name,enabled,platform_admin) values (?,?,?,?,true,false)",admin,TestTokens.ISSUER,"admin","Synthetic Admin");
        jdbc.update("insert into app_user(id,issuer,subject,display_name,enabled,platform_admin) values (?,?,?,?,true,false)",reader,TestTokens.ISSUER,"reader","Synthetic Reader");
        jdbc.update("insert into membership values (?,?,?)",admin,a,"ENTITY_ADMIN");
        jdbc.update("insert into membership values (?,?,?)",reader,a,"AUDITOR");
    }
    @Test void migrationAndMappingsInitialize(){assertTrue(jdbc.queryForObject("select success from flyway_schema_history where version='1'",Boolean.class));}
    @Test void unauthenticatedAndInvalidTokenRejected() throws Exception {
        mvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me").header("Authorization","Bearer invalid")).andExpect(status().isUnauthorized());
    }
    @Test void scopeIsNotTakenFromRequest() throws Exception {
        mvc.perform(get("/api/v1/legal-entities").header("Authorization",bearer("reader"))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(a.toString()));
        mvc.perform(get("/api/v1/legal-entities/"+b+"/branches").header("Authorization",bearer("admin"))).andExpect(status().isForbidden());
    }
    @Test void readerCannotWriteOrGrantRoles() throws Exception {
        mvc.perform(post("/api/v1/legal-entities/"+a+"/branches").header("Authorization",bearer("reader")).contentType("application/json").content("{\"code\":\"B1\",\"name\":\"Synthetic branch\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/legal-entities/"+a+"/members").header("Authorization",bearer("reader")).contentType("application/json").content("{\"subject\":\"reader\",\"displayName\":\"Reader\",\"role\":\"ENTITY_ADMIN\"}")).andExpect(status().isForbidden());
    }
    @Test void branchCreateAuditsAndDuplicateRollsBack() throws Exception {
        String path="/api/v1/legal-entities/"+a+"/branches";
        for(int i=0;i<2;i++)mvc.perform(post(path).header("Authorization",bearer("admin")).contentType("application/json").content("{\"code\":\"B1\",\"name\":\"Synthetic branch\"}")).andExpect(status().is(i==0?201:409));
        assertEquals(1,jdbc.queryForObject("select count(*) from branch",Integer.class));
        assertEquals(1,jdbc.queryForObject("select count(*) from audit_log",Integer.class));
    }
    @Test void foreignEntityObjectCannotBeUpdated() throws Exception {
        UUID foreign=UUID.randomUUID();jdbc.update("insert into branch values (?,?,?,?)",foreign,b,"FOREIGN","Other entity branch");
        mvc.perform(put("/api/v1/legal-entities/"+a+"/branches/"+foreign).header("Authorization",bearer("admin")).contentType("application/json").content("{\"code\":\"EDIT\",\"name\":\"Bad edit\"}")).andExpect(status().isNotFound());
        assertEquals("FOREIGN",jdbc.queryForObject("select code from branch where id=?",String.class,foreign));
    }
    @Test void validationAndPaginationAreBounded() throws Exception {
        mvc.perform(post("/api/v1/legal-entities/"+a+"/branches").header("Authorization",bearer("admin")).contentType("application/json").content("{\"code\":\"\",\"name\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/legal-entities/"+a+"/customers?size=1000").header("Authorization",bearer("reader"))).andExpect(status().isBadRequest());
    }
    @Test void disabledAndUnprovisionedUsersDenied() throws Exception {
        mvc.perform(get("/api/v1/me").header("Authorization",bearer("unknown"))).andExpect(status().isForbidden());
        jdbc.update("update app_user set enabled=false where id=?",reader);
        mvc.perform(get("/api/v1/me").header("Authorization",bearer("reader"))).andExpect(status().isForbidden());
    }
    @Test void membershipGrantAndRevokeAreScopedAndAudited() throws Exception {
        mvc.perform(post("/api/v1/legal-entities/"+a+"/members").header("Authorization",bearer("admin")).contentType("application/json").content("{\"subject\":\"new-user\",\"displayName\":\"Synthetic New User\",\"role\":\"FINANCE\"}")).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/me").header("Authorization",bearer("new-user"))).andExpect(status().isOk());
        UUID id=jdbc.queryForObject("select id from app_user where subject='new-user'",UUID.class);
        mvc.perform(delete("/api/v1/legal-entities/"+a+"/members/"+id+"/FINANCE").header("Authorization",bearer("admin"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/legal-entities/"+a).header("Authorization",bearer("new-user"))).andExpect(status().isForbidden());
        assertEquals(2,jdbc.queryForObject("select count(*) from audit_log",Integer.class));
    }
    @Test void customerCreationAndAuditStreamAreProtected() throws Exception {
        mvc.perform(post("/api/v1/legal-entities/"+a+"/customers").header("Authorization",bearer("admin")).contentType("application/json").content("{\"externalCode\":\"C1\",\"name\":\"Synthetic Customer\"}")).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/legal-entities/"+a+"/customers").header("Authorization",bearer("reader"))).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("update audit_log set action='MODIFIED'"));
        assertThrows(org.springframework.dao.DataAccessException.class,()->jdbc.update("delete from audit_log"));
    }
    @Test void platformAdministratorIsServerControlled() throws Exception {
        mvc.perform(post("/api/v1/organizations").header("Authorization",bearer("admin")).contentType("application/json").content("{\"code\":\"NEW\",\"name\":\"Synthetic New Group\"}")).andExpect(status().isForbidden());
        jdbc.update("update app_user set platform_admin=true where id=?",admin);
        mvc.perform(post("/api/v1/organizations").header("Authorization",bearer("admin")).contentType("application/json").content("{\"code\":\"NEW\",\"name\":\"Synthetic New Group\"}")).andExpect(status().isCreated());
    }
    @Test void updatesPersistWithoutCrossEntityLeakage() throws Exception {
        UUID id=UUID.randomUUID();jdbc.update("insert into customer(id,entity_id,external_code,name) values (?,?,?,?)",id,a,"C1","Synthetic Before");
        mvc.perform(put("/api/v1/legal-entities/"+a+"/customers/"+id).header("Authorization",bearer("admin")).contentType("application/json").content("{\"externalCode\":\"C1\",\"name\":\"Synthetic After\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Synthetic After"));
        mvc.perform(get("/api/v1/legal-entities/"+a+"/customers").header("Authorization",bearer("reader"))).andExpect(jsonPath("$.items[0].name").value("Synthetic After"));
        mvc.perform(get("/api/v1/legal-entities/"+b+"/customers").header("Authorization",bearer("reader"))).andExpect(status().isForbidden());
    }
    @Test void openApiDeclaresBearerSecurity() throws Exception {
        mvc.perform(get("/v3/api-docs").header("Authorization",bearer("admin"))).andExpect(status().isOk()).andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }
}
