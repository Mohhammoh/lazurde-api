package com.lazurde.einvoice.core;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"lazurde.simulation.enabled=true",
    "lazurde.simulation.key-password=synthetic-test-password-only",
    "lazurde.simulation.archive-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="})
@AutoConfigureMockMvc @ActiveProfiles("core") @Testcontainers @Import(InvoiceIT.TokenConfig.class)
class SimulatedAuthorityIT {
    @Container static PostgreSQLContainer<?> postgres=new PostgreSQLContainer<>("postgres:17-alpine");
    static final Path vault=temporary();
    static Path temporary(){try{return Files.createTempDirectory("lazurde-test-vault-");}catch(Exception e){throw new IllegalStateException(e);}}
    @DynamicPropertySource static void properties(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",postgres::getJdbcUrl);r.add("spring.datasource.username",postgres::getUsername);
        r.add("spring.datasource.password",postgres::getPassword);r.add("lazurde.simulation.key-directory",vault::toString);
    }
    @Autowired MockMvc mvc; @Autowired JdbcTemplate db; @Autowired ObjectMapper json;
    UUID entity,other,invoice,branch,customer;
    String auth(){return "Bearer "+TestTokens.token("operator");}
    String base(){return "/api/v1/legal-entities/"+entity+"/simulation";}
    String xml="""
        <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
            xmlns:b="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2"
            xmlns:a="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2">
          <b:ID>SYNTH-1</b:ID>
          <a:LegalMonetaryTotal><b:PayableAmount currencyID="SAR">115.00</b:PayableAmount></a:LegalMonetaryTotal>
        </Invoice>
        """;
    @Test void refusesUnrelatedArchive() throws Exception {
        for(String invalid:List.of(xml.replace("SYNTH-1","OTHER"),xml.replace("115.00","99.00"),xml.replace("SAR","AED")))
            mvc.perform(post(base()+"/invoices/"+invoice+"/archive").header("Authorization",auth()).contentType("application/json")
                .content(json.writeValueAsString(Map.of("xml",invalid)))).andExpect(status().isBadRequest());
    }
    @BeforeEach void seed() throws Exception {
        db.execute("TRUNCATE organization,app_user CASCADE");
        UUID org=UUID.randomUUID(),user=UUID.randomUUID();
        entity=UUID.randomUUID();other=UUID.randomUUID();branch=UUID.randomUUID();customer=UUID.randomUUID();
        db.update("insert into organization values (?,?,?)",org,"SYNTH","Synthetic");
        db.update("insert into legal_entity(id,organization_id,code,name,country) values (?,?,?,?,?)",entity,org,"A","Synthetic A","SA");
        db.update("insert into legal_entity(id,organization_id,code,name,country) values (?,?,?,?,?)",other,org,"B","Synthetic B","SA");
        db.update("insert into app_user values (?,?,?,?,true,false)",user,TestTokens.ISSUER,"operator","Synthetic Operator");
        db.update("insert into membership values (?,?,?)",user,entity,"ENTITY_ADMIN");
        db.update("insert into branch values (?,?,?,?)",branch,entity,"B","Synthetic Branch");
        db.update("insert into customer values (?,?,?,?,?)",customer,entity,"C","Synthetic Customer",null);
        String body=json.writeValueAsString(Map.of("branchId",branch,"customerId",customer,"sourceSystem","TEST","sourceNumber","SYNTH-1",
            "currency","SAR","lines",List.of(Map.of("description","Synthetic","quantity",1,"unitCode","PCE","unitPrice",100,"discount",0,"taxCategory","S","taxRate",15))));
        mvc.perform(post("/api/v1/legal-entities/"+entity+"/invoices").header("Authorization",auth()).header("Idempotency-Key","synth")
            .contentType("application/json").content(body)).andExpect(status().isCreated());
        invoice=db.queryForObject("select id from invoice where entity_id=?",UUID.class,entity);
    }
    void archive() throws Exception {
        mvc.perform(post(base()+"/invoices/"+invoice+"/archive").header("Authorization",auth()).contentType("application/json")
            .content(json.writeValueAsString(Map.of("xml",xml)))).andExpect(status().isOk());
    }
    @Test void timeoutReconcilesAndArchiveIsEncryptedAndScoped() throws Exception {
        mvc.perform(post(base()+"/credentials/renew").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(jsonPath("$.environment").value("SIMULATED"));
        archive();
        byte[] ciphertext=db.queryForObject("select ciphertext from invoice_archive where invoice_id=?",byte[].class,invoice);
        assertFalse(Arrays.equals(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8),ciphertext));
        mvc.perform(get(base()+"/invoices/"+invoice+"/archive").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(content().string(xml));
        mvc.perform(post(base()+"/invoices/"+invoice+"/submit").header("Authorization",auth()).contentType("application/json")
            .content("{\"mode\":\"REPORTING\",\"scenario\":\"TIMEOUT\"}")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SIMULATED_UNKNOWN"));
        mvc.perform(post(base()+"/invoices/"+invoice+"/reconcile").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SIMULATED_ACCEPTED"));
        mvc.perform(get(base()+"/invoices/"+invoice+"/history").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/v1/legal-entities/"+other+"/simulation/invoices/"+invoice+"/archive").header("Authorization",auth()))
            .andExpect(status().isForbidden());
        assertEquals("NOT_VALIDATED",db.queryForObject("select regulatory_status from invoice where id=?",String.class,invoice));
    }
    @Test void renewalRetiresPriorCredentialAndRejectsUnsafeXml() throws Exception {
        mvc.perform(post(base()+"/credentials/renew").header("Authorization",auth())).andExpect(status().isOk());
        mvc.perform(post(base()+"/credentials/renew").header("Authorization",auth())).andExpect(status().isOk());
        assertEquals(1,db.queryForObject("select count(*) from simulated_credential where status='RETIRED'",Integer.class));
        mvc.perform(post(base()+"/invoices/"+invoice+"/archive").header("Authorization",auth()).contentType("application/json")
            .content(json.writeValueAsString(Map.of("xml","<!DOCTYPE x [<!ENTITY a SYSTEM 'file:///etc/passwd'>]><x>&a;</x>"))))
            .andExpect(status().isBadRequest());
        mvc.perform(post(base()+"/invoices/"+invoice+"/submit").header("Authorization",auth()).contentType("application/json")
            .content("{\"mode\":\"CLEARANCE\",\"scenario\":\"ACCEPT\"}")).andExpect(status().isConflict());
    }
    @Test void csrIsSignedAndExpiredCredentialCannotSubmit() throws Exception {
        mvc.perform(post(base()+"/credentials/renew").header("Authorization",auth())).andExpect(status().isOk());
        byte[] csr=mvc.perform(get(base()+"/credentials/active/csr").header("Authorization",auth()))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        var request=new org.bouncycastle.pkcs.PKCS10CertificationRequest(csr);
        var provider=new org.bouncycastle.jce.provider.BouncyCastleProvider();
        assertTrue(request.isSignatureValid(new org.bouncycastle.operator.jcajce.JcaContentVerifierProviderBuilder()
            .setProvider(provider).build(request.getSubjectPublicKeyInfo())));
        archive();
        db.update("update simulated_credential set expires_at=now()-interval '1 day' where entity_id=?",entity);
        mvc.perform(post(base()+"/invoices/"+invoice+"/submit").header("Authorization",auth()).contentType("application/json")
            .content("{\"mode\":\"CLEARANCE\",\"scenario\":\"ACCEPT\"}")).andExpect(status().isConflict());
    }
    @Test void rejectionAndReplayRemainSimulated() throws Exception {
        mvc.perform(post(base()+"/credentials/renew").header("Authorization",auth())).andExpect(status().isOk());
        archive();
        String path=base()+"/invoices/"+invoice+"/submit";
        for(int i=0;i<2;i++)mvc.perform(post(path).header("Authorization",auth()).contentType("application/json")
            .content("{\"mode\":\"CLEARANCE\",\"scenario\":\"REJECT\"}")).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SIMULATED_REJECTED"));
        assertEquals(1,db.queryForObject("select count(*) from simulated_delivery",Integer.class));
    }
}
