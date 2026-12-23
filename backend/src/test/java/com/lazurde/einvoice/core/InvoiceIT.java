package com.lazurde.einvoice.core;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import org.apache.pdfbox.Loader;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="local.validation.initial=600000") @AutoConfigureMockMvc @ActiveProfiles("core") @Testcontainers
@Import(InvoiceIT.TokenConfig.class)
class InvoiceIT {
    @Container static PostgreSQLContainer<?> postgres=new PostgreSQLContainer<>("postgres:17-alpine");
    @DynamicPropertySource static void db(DynamicPropertyRegistry r){r.add("spring.datasource.url",postgres::getJdbcUrl);r.add("spring.datasource.username",postgres::getUsername);r.add("spring.datasource.password",postgres::getPassword);}
    @TestConfiguration static class TokenConfig { @Bean @Primary JwtDecoder decoder() throws Exception {var d=NimbusJwtDecoder.withPublicKey(TestTokens.KEY.toRSAPublicKey()).build();d.setJwtValidator(JwtPolicy.validator(TestTokens.ISSUER,"lazurde-api"));return d;} }
    @Autowired MockMvc mvc; @Autowired JdbcTemplate db;
    @Autowired LocalDocumentChain chains; @Autowired LocalSdkReports reports;
    UUID org,entity,other,branch,customer,user;
    String auth(){return "Bearer "+TestTokens.token("operator");}
    String body(){return ("{\"branchId\":\"%s\",\"customerId\":\"%s\",\"sourceSystem\":\"POS\",\"sourceNumber\":\"INV-001\",\"currency\":\"SAR\",\"lines\":[{\"description\":\"Synthetic ring\",\"quantity\":2,\"unitCode\":\"EA\",\"unitPrice\":100,\"discount\":0,\"taxCategory\":\"S\",\"taxRate\":15}]} ").formatted(branch,customer).trim();}
    @BeforeEach void seed(){
        db.execute("TRUNCATE retry_attempt,processing_job,invoice_tax,invoice_item,invoice,audit_log,membership,branch,customer,source_application,product,legal_entity,organization,app_user CASCADE");
        org=UUID.randomUUID();entity=UUID.randomUUID();other=UUID.randomUUID();branch=UUID.randomUUID();customer=UUID.randomUUID();user=UUID.randomUUID();
        db.update("insert into organization values (?,?,?)",org,"SYNTH","Synthetic Group");
        db.update("insert into legal_entity(id,organization_id,code,name,country) values (?,?,?,?,?)",entity,org,"SA-A","Synthetic A","SA");
        db.update("insert into legal_entity(id,organization_id,code,name,country) values (?,?,?,?,?)",other,org,"AE-B","Synthetic B","AE");
        db.update("insert into app_user values (?,?,?,?,true,false)",user,TestTokens.ISSUER,"operator","Synthetic Operator");
        db.update("insert into membership values (?,?,?)",user,entity,"FINANCE");
        db.update("insert into branch values (?,?,?,?)",branch,entity,"DEMO","Synthetic Branch");
        db.update("insert into customer values (?,?,?,?,?)",customer,entity,"DEMO-CUSTOMER","Synthetic Customer",null);
        db.update("insert into source_application values (?,?,?,?)",UUID.randomUUID(),entity,"POS_DEMO","Synthetic POS");
    }
    @Test void calculatesDecimalTotalsAndCreatesOneOutboxJob() throws Exception {mvc.perform(post("/api/v1/legal-entities/"+entity+"/invoices").header("Authorization",auth()).header("Idempotency-Key","idem-1").contentType("application/json").content(body())).andExpect(status().isCreated()).andExpect(jsonPath("$.subtotal").value(200.00)).andExpect(jsonPath("$.taxTotal").value(30.00)).andExpect(jsonPath("$.grandTotal").value(230.00)).andExpect(jsonPath("$.regulatoryStatus").value("NOT_VALIDATED"));assertEquals(1,db.queryForObject("select count(*) from invoice",Integer.class));assertEquals(1,db.queryForObject("select count(*) from processing_job",Integer.class));}
    @Test void erpPosContractAcceptsRegisteredSourceAndReplaysSafely() throws Exception {
        String root="/api/v1/legal-entities/"+entity+"/integrations/erp-pos";
        String payload=("{\"sourceApplication\":\"POS_DEMO\",\"externalInvoiceNumber\":\"POS-001\",\"branchId\":\"%s\",\"customerId\":\"%s\",\"currency\":\"SAR\",\"lines\":[{\"description\":\"POS item\",\"quantity\":1,\"unitCode\":\"EA\",\"unitPrice\":100,\"discount\":0,\"taxCategory\":\"S\",\"taxRate\":15}]} ").formatted(branch,customer).trim();
        mvc.perform(get(root+"/contract").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("lazurde.erp-pos.invoice-intake")).andExpect(jsonPath("$.version").value("v1"));
        mvc.perform(post(root+"/invoices").header("Authorization",auth()).header("Idempotency-Key","pos-1").contentType("application/json").content(payload))
            .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("ACCEPTED_FOR_LOCAL_PROCESSING"));
        mvc.perform(post(root+"/invoices").header("Authorization",auth()).header("Idempotency-Key","pos-1").contentType("application/json").content(payload))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REPLAYED")).andExpect(jsonPath("$.replay").value(true));
        assertEquals(1,db.queryForObject("select count(*) from invoice where source_system='POS_DEMO'",Integer.class));
    }
    @Test void erpPosContractRejectsUnregisteredSourceAndWrongEntity() throws Exception {
        String root="/api/v1/legal-entities/"+entity+"/integrations/erp-pos";
        String payload=("{\"sourceApplication\":\"UNKNOWN\",\"externalInvoiceNumber\":\"POS-002\",\"branchId\":\"%s\",\"customerId\":\"%s\",\"currency\":\"SAR\",\"lines\":[{\"description\":\"POS item\",\"quantity\":1,\"unitCode\":\"EA\",\"unitPrice\":100,\"discount\":0,\"taxCategory\":\"S\",\"taxRate\":15}]} ").formatted(branch,customer).trim();
        mvc.perform(post(root+"/invoices").header("Authorization",auth()).header("Idempotency-Key","pos-2").contentType("application/json").content(payload)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/legal-entities/"+other+"/integrations/erp-pos/contract").header("Authorization",auth())).andExpect(status().isOk());
        mvc.perform(post("/api/v1/legal-entities/"+other+"/integrations/erp-pos/invoices").header("Authorization",auth()).header("Idempotency-Key","pos-3").contentType("application/json").content(payload)).andExpect(status().isForbidden());
    }
    @Test void idempotencyReturnsOriginalAndRejectsChangedPayload() throws Exception {var path="/api/v1/legal-entities/"+entity+"/invoices";var first=mvc.perform(post(path).header("Authorization",auth()).header("Idempotency-Key","same").contentType("application/json").content(body())).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();mvc.perform(post(path).header("Authorization",auth()).header("Idempotency-Key","same").contentType("application/json").content(body())).andExpect(status().isOk()).andExpect(content().json(first));mvc.perform(post(path).header("Authorization",auth()).header("Idempotency-Key","same").contentType("application/json").content(body().replace("100","101"))).andExpect(status().isConflict());assertEquals(1,db.queryForObject("select count(*) from invoice",Integer.class));}
    @Test void duplicateSourceNumberIsRejected() throws Exception {var path="/api/v1/legal-entities/"+entity+"/invoices";mvc.perform(post(path).header("Authorization",auth()).header("Idempotency-Key","a").contentType("application/json").content(body())).andExpect(status().isCreated());mvc.perform(post(path).header("Authorization",auth()).header("Idempotency-Key","b").contentType("application/json").content(body())).andExpect(status().isConflict());}
    @Test void crossEntityReferencesAndUnauthorizedAccessFail() throws Exception {var bad=body().replace(branch.toString(),UUID.randomUUID().toString());mvc.perform(post("/api/v1/legal-entities/"+other+"/invoices").header("Authorization",auth()).header("Idempotency-Key","x").contentType("application/json").content(bad)).andExpect(status().isForbidden());mvc.perform(get("/api/v1/legal-entities/"+other+"/invoices").header("Authorization",auth())).andExpect(status().isForbidden());}
    @Test void invalidTaxAndDiscountAreRejectedBeforeWrites() throws Exception {var path="/api/v1/legal-entities/"+entity+"/invoices";mvc.perform(post(path).header("Authorization",auth()).header("Idempotency-Key","bad-tax").contentType("application/json").content(body().replace("\"taxRate\":15","\"taxRate\":0"))).andExpect(status().isBadRequest());mvc.perform(post(path).header("Authorization",auth()).header("Idempotency-Key","bad-discount").contentType("application/json").content(body().replace("\"discount\":0","\"discount\":201"))).andExpect(status().isBadRequest());assertEquals(0,db.queryForObject("select count(*) from invoice",Integer.class));}
    @Test void missingIdempotencyAndPaginationBoundsAreRejected() throws Exception {mvc.perform(post("/api/v1/legal-entities/"+entity+"/invoices").header("Authorization",auth()).contentType("application/json").content(body())).andExpect(status().isBadRequest());mvc.perform(get("/api/v1/legal-entities/"+entity+"/invoices?size=101").header("Authorization",auth())).andExpect(status().isBadRequest());}
    @Test void mixedTaxCategoriesAggregateSeparately() throws Exception {var mixed=body().replace("\"taxRate\":15}]}", "\"taxRate\":15},{\"description\":\"Synthetic service\",\"quantity\":1,\"unitCode\":\"EA\",\"unitPrice\":50,\"discount\":0,\"taxCategory\":\"Z\",\"taxRate\":0}]}");mvc.perform(post("/api/v1/legal-entities/"+entity+"/invoices").header("Authorization",auth()).header("Idempotency-Key","mixed").contentType("application/json").content(mixed)).andExpect(status().isCreated()).andExpect(jsonPath("$.subtotal").value(250.00)).andExpect(jsonPath("$.taxTotal").value(30.00)).andExpect(jsonPath("$.taxes.length()").value(2));}
    @Test void localChainAndReportsKeepRegulatoryStatusUnvalidated() throws Exception {
        mvc.perform(post("/api/v1/legal-entities/"+entity+"/invoices").header("Authorization",auth()).header("Idempotency-Key","chain")
            .contentType("application/json").content(body())).andExpect(status().isCreated());
        UUID invoice=db.queryForObject("select id from invoice where entity_id=?",UUID.class,entity);
        UUID device=UUID.randomUUID();
        String hash=Base64.getEncoder().encodeToString(new byte[32]);
        chains.initialize(entity,device,hash);
        var first=chains.reserve(entity,device,invoice);
        assertEquals(1,first.counter());
        assertEquals(first,chains.reserve(entity,device,invoice));
        assertThrows(IllegalArgumentException.class,()->chains.complete(entity,device,invoice,"invalid"));
        chains.complete(entity,device,invoice,hash);
        assertThrows(IllegalStateException.class,()->chains.complete(entity,device,invoice,hash));
        reports.record(entity,invoice,"3.0.8","a".repeat(64),"b".repeat(64),true);
        assertEquals("NOT_VALIDATED",db.queryForObject("select regulatory_status from invoice where id=?",String.class,invoice));
        assertEquals(1,db.queryForObject("select count(*) from local_sdk_report where invoice_id=?",Integer.class,invoice));
    }
    @Test void dashboardSearchSummaryAndPreviewAreScoped() throws Exception {
        String root="/api/v1/legal-entities/"+entity;
        mvc.perform(post(root+"/invoices").header("Authorization",auth()).header("Idempotency-Key","dashboard")
            .contentType("application/json").content(body())).andExpect(status().isCreated());
        UUID id=db.queryForObject("select id from invoice where entity_id=?",UUID.class,entity);
        mvc.perform(get(root+"/invoices").param("query","inv-001").param("type","INVOICE").param("status","ACCEPTED")
            .header("Authorization",auth())).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        mvc.perform(get(root+"/invoices").param("query","missing").header("Authorization",auth()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get(root+"/invoices").param("type","INVALID").header("Authorization",auth())).andExpect(status().isBadRequest());
        mvc.perform(get(root+"/dashboard").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(jsonPath("$.invoiceCount").value(1)).andExpect(jsonPath("$.totals[0].total").value(230));
        mvc.perform(get(root+"/invoices/"+id+"/processing").header("Authorization",auth()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        mvc.perform(get("/api/v1/legal-entities/"+other+"/invoices/"+id+"/processing").header("Authorization",auth()))
            .andExpect(status().isForbidden());
        byte[] pdf=mvc.perform(get(root+"/invoices/"+id+"/preview.pdf").header("Authorization",auth()))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try(var doc=Loader.loadPDF(pdf)){assertEquals(1,doc.getNumberOfPages());}
        mvc.perform(get("/api/v1/legal-entities/"+other+"/dashboard").header("Authorization",auth())).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/legal-entities/"+other+"/invoices/"+id+"/preview.pdf").header("Authorization",auth())).andExpect(status().isForbidden());
    }
    @Test void dashboardPreferencesRequireAdminAndValidateTimezone() throws Exception {
        String root="/api/v1/legal-entities/"+entity+"/dashboard";
        String input="{\"language\":\"ar\",\"theme\":\"dark\",\"timezone\":\"Asia/Riyadh\"}";
        mvc.perform(put(root+"/preferences").header("Authorization",auth()).contentType("application/json").content(input)).andExpect(status().isForbidden());
        db.update("insert into membership values (?,?,?)",user,entity,"ENTITY_ADMIN");
        mvc.perform(put(root+"/preferences").header("Authorization",auth()).contentType("application/json").content(input))
            .andExpect(status().isOk()).andExpect(jsonPath("$.language").value("ar"));
        mvc.perform(get(root+"/preferences").header("Authorization",auth())).andExpect(status().isOk()).andExpect(jsonPath("$.theme").value("dark"));
        mvc.perform(put(root+"/preferences").header("Authorization",auth()).contentType("application/json")
            .content(input.replace("Asia/Riyadh","invalid"))).andExpect(status().isBadRequest());
        mvc.perform(get(root+"/integration").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(jsonPath("$.externalSubmissionsEnabled").value(false));
    }
    private int reviewPost(String key, String json) throws Exception {
        return mvc.perform(post("/api/v1/legal-entities/"+entity+"/invoices").header("Authorization",auth()).header("Idempotency-Key",key).contentType("application/json").content(json)).andReturn().getResponse().getStatus();
    }
    @Test void reviewDecimalRates() throws Exception {
        String add=body().substring(body().indexOf("[{")+1,body().length()-2);
        String two=body().replace("}]}", "},"+add.replace("\"taxRate\":15","\"taxRate\":15.00")+"]}");
        int mixed=reviewPost("check",two);
        int control=reviewPost("check2",two.replace("15.00","15").replace("INV-001","INV-002"));
        assertEquals(201,mixed);assertEquals(201,control);
    }
    @Test void reviewRounding() throws Exception {
        int status=reviewPost("precision",body().replace("\"unitPrice\":100","\"unitPrice\":0.0049999").replace("\"quantity\":2","\"quantity\":1000000"));
        assertEquals(400,status);
    }
    @Test void reviewSimultaneousRetry() throws Exception {
        final int n=5;
        var barrier=new java.util.concurrent.CyclicBarrier(n);
        try(var executor=java.util.concurrent.Executors.newFixedThreadPool(n)){
          var attempts=new ArrayList<java.util.concurrent.Future<Integer>>();
          for(int i=0;i<n;i++)attempts.add(executor.submit(()->{barrier.await(10,java.util.concurrent.TimeUnit.SECONDS);return reviewPost("common",body());}));
          List<Integer> responses=new ArrayList<>(); for(var f:attempts)responses.add(f.get(40,java.util.concurrent.TimeUnit.SECONDS));
          assertEquals(1,Collections.frequency(responses,201));assertEquals(4,Collections.frequency(responses,200));assertEquals(1,db.queryForObject("select count(*) from processing_job",Integer.class));assertEquals(1,db.queryForObject("select count(*) from invoice_snapshot",Integer.class));
        }
    }
    @Test void reviewNotes() throws Exception {
        int creation=reviewPost("invoice", body());
        UUID id=db.queryForObject("select id from invoice", UUID.class);
        String credit=body().replace("\"currency\":\"SAR\"","\"documentType\":\"CREDIT_NOTE\",\"originalInvoiceId\":\""+id+"\",\"currency\":\"AED\"").replace("INV-001","C-001");
        int note=reviewPost("note",credit);
        assertEquals(201,creation);assertEquals(400,note);
    }
    @Test void reviewListInput() throws Exception {
        String nullElement=body().substring(0,body().indexOf("[{"))+"[null]}";
        assertEquals(400,reviewPost("empty-line",nullElement));
    }

    @Autowired ValidationWorker worker;
    @Test void recoversExpiredJobAndChecksTotals() throws Exception {
        assertEquals(201,reviewPost("worker",body()));
        db.update("update processing_job set status='PROCESSING',lease_until=now()-interval '1 minute'");
        worker.process();
        worker.process();
        assertEquals("COMPLETED",db.queryForObject("select status from processing_job",String.class));
        assertEquals(1,db.queryForObject("select count(*) from retry_attempt",Integer.class));
        assertEquals("NOT_VALIDATED",db.queryForObject("select regulatory_status from invoice",String.class));
    }
    @Test void missingSnapshotStopsAfterThreeTries() throws Exception {
        assertEquals(201,reviewPost("legacy",body()));
        db.execute("truncate invoice_snapshot");
        for(int n=0;n<4;n++){
            db.update("update processing_job set available_at=now()");
            worker.process();
        }
        assertEquals("DEAD_LETTER",db.queryForObject("select status from processing_job",String.class));
        assertEquals(3,db.queryForObject("select count(*) from retry_attempt",Integer.class));
    }

    @Test void bilingualPreviewWrapsLongDescriptions() throws Exception {
        assertEquals(201,reviewPost("arabic",body().replace("Synthetic ring","خاتم ذهب ".repeat(45))));
        var id=db.queryForObject("select id from invoice",UUID.class);
        byte[] pdf=mvc.perform(get("/api/v1/legal-entities/"+entity+"/invoices/"+id+"/preview.pdf")
            .header("Authorization",auth())).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try(var document=Loader.loadPDF(pdf)){
            var image=new org.apache.pdfbox.rendering.PDFRenderer(document).renderImage(0);
            int ink=0;
            for(int x=0;x<image.getWidth();x++)for(int y=145;y<230;y++)if(image.getRGB(x,y)!=-1)ink++;
            assertTrue(ink>500);
        }
    }

    @Test void correctCreditReducesOutboundTotalsAndPreservesReason() throws Exception {
        assertEquals(201,reviewPost("original",body()));
        UUID id=db.queryForObject("select id from invoice",UUID.class);
        String credit=body().replace("INV-001","NOTE-001").replace("\"quantity\":2","\"quantity\":1")
            .replace("\"currency\":","\"documentType\":\"CREDIT_NOTE\",\"originalInvoiceId\":\""+id+"\",\"noteReason\":\"Return\",\"currency\":");
        assertEquals(201,reviewPost("credit",credit));
        String root="/api/v1/legal-entities/"+entity;
        mvc.perform(get(root+"/dashboard").header("Authorization",auth())).andExpect(status().isOk())
            .andExpect(jsonPath("$.totals[0].total").value(115)).andExpect(jsonPath("$.trends[0].vat").value(15));
        mvc.perform(get(root+"/invoices").param("branch",branch.toString()).param("customer",customer.toString())
            .param("processing","PENDING").param("minimum","100").param("maximum","150").header("Authorization",auth()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].sourceNumber").value("NOTE-001"));
        mvc.perform(get(root+"/audit-events").param("from","2000-01-01").param("to","2099-01-01").header("Authorization",auth()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].actorId").value(user.toString()));
    }
}
