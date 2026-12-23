package com.lazurde.einvoice.core;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@org.springframework.test.context.TestPropertySource(properties="local.validation.initial=600000")
@org.springframework.test.annotation.DirtiesContext
class SdkWorkflowGate extends SimulatedAuthorityIT {
    @Autowired ValidationWorker validation;
    @Autowired LocalDocumentChain chain;
    @Autowired InvoiceService invoices;
    @Autowired LocalSdkReports reports;
    @Autowired LocalSimulationVault keys;
    @Autowired TransactionTemplate tx;

    @Test void savedInvoiceThroughSdkAndEncryptedArchive() throws Exception {
        validation.process();
        var pipeline=new LocalSdkPipeline(db,invoices,chain,reports,keys,json);
        tx.executeWithoutResult(status->{
            try{pipeline.runOnce();pipeline.runOnce();}
            catch(Exception e){throw new IllegalStateException(e);}
        });
        assertEquals(1,db.queryForObject("select count(*) from local_sdk_report where invoice_id=? and assessment='LOCAL_SDK_PASSED'",Integer.class,invoice),()->db.queryForList("select stages,rule_codes from local_sdk_report").toString());
        assertEquals(1,db.queryForObject("select count(*) from invoice_archive where invoice_id=?",Integer.class,invoice),()->db.queryForList("select stages,rule_codes from local_sdk_report").toString());
        assertEquals(2,db.queryForObject("select next_counter from local_document_chain where entity_id=?",Integer.class,entity));
        assertEquals("NOT_VALIDATED",db.queryForObject("select regulatory_status from invoice where id=?",String.class,invoice));

        var second=json.writeValueAsString(java.util.Map.of("branchId",branch,"customerId",customer,"sourceSystem","TEST",
            "sourceNumber","SYNTH-2","currency","SAR","lines",java.util.List.of(java.util.Map.of("description","Second", "quantity",1,
            "unitCode","PCE","unitPrice",100,"discount",0,"taxCategory","S","taxRate",15))));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/legal-entities/"+entity+"/invoices")
            .header("Authorization",auth()).header("Idempotency-Key","second").contentType("application/json").content(second))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated());
        validation.process();
        tx.executeWithoutResult(status->{
            try{pipeline.runOnce();}catch(Exception e){throw new IllegalStateException(e);}
        });
        assertEquals(2,db.queryForObject("select count(*) from invoice_archive",Integer.class),
            ()->db.queryForList("select stages,rule_codes from local_sdk_report").toString());
        assertEquals(1,db.queryForObject("select count(*) from local_document_identity a join local_document_identity b on a.document_hash=b.previous_hash where a.counter=1 and b.counter=2",Integer.class));
    }
}
