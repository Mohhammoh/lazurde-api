package com.lazurde.einvoice.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.nio.file.*;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;

/** Opt-in synthetic fixture workflow. There is no external transport. */
@Service @Profile("core")
@ConditionalOnProperty(name="local.sdk.enabled",havingValue="true")
public class LocalSdkPipeline {
    private final JdbcTemplate db;
    private final InvoiceService invoices;
    private final LocalDocumentChain chain;
    private final LocalSdkReports reports;
    private final LocalSimulationVault vault;
    private final ObjectMapper json;
    public LocalSdkPipeline(JdbcTemplate db,InvoiceService invoices,LocalDocumentChain chain,
        LocalSdkReports reports,LocalSimulationVault vault,ObjectMapper json){
        this.db=db;this.invoices=invoices;this.chain=chain;this.reports=reports;this.vault=vault;this.json=json;
    }
    private static UnsignedUblMapper.Party fixture(String name,String vat){
        return new UnsignedUblMapper.Party(name,vat,"Test Street","1234","5678","Test District","Riyadh","12345","Riyadh","SA");
    }

    @Scheduled(fixedDelay=15000,initialDelay=15000)
    @Transactional(rollbackFor=Exception.class)
    public void runOnce() throws Exception {
        var rows=db.queryForList("""
            select j.invoice_id,j.entity_id,s.issuer->>'name' seller,s.buyer->>'name' buyer,
                   s.note_reason,o.source_number original
            from processing_job j join invoice_snapshot s on s.entity_id=j.entity_id and s.invoice_id=j.invoice_id
            join invoice i on i.id=j.invoice_id and i.entity_id=j.entity_id
            left join invoice o on o.id=i.original_invoice_id and o.entity_id=i.entity_id
            where j.status='COMPLETED' and j.job_type='LOCAL_VALIDATION'
              and s.issuer->>'country'='SA' and i.direction='OUTBOUND' and i.currency='SAR'
              and not exists(select 1 from invoice_item l where l.invoice_id=i.id and (l.discount<>0 or l.tax_category<>'S'))
              and not exists(select 1 from local_sdk_report r where r.invoice_id=i.id)
              and not exists(select 1 from invoice_archive a where a.invoice_id=i.id)
            order by j.created_at,j.id limit 1 for update of j skip locked
            """);
        if(rows.isEmpty())return;
        var row=rows.get(0);
        UUID entity=(UUID)row.get("entity_id"), id=(UUID)row.get("invoice_id");
        var invoice=invoices.load(entity,id);
        // One explicitly synthetic device per entity. Use the SDK sample's initial PIH.
        db.update("""
            insert into local_document_chain(entity_id,device_id,next_counter,previous_hash)
            values(?,?,1,?) on conflict do nothing
            """,entity,entity,"NWZlY2ViNjZmZmM4NmYzOGQ5NTI3ODZjNmQ2OTZjNzljMmRiYzIzOWRkNGU5MWI0NjcyOWQ3M2EyN2ZiNTdlOQ==");
        var identity=chain.reserve(entity,entity,id);
        var xml=new UnsignedUblMapper().map(invoice,
            fixture((String)row.get("seller"),"300000000000003"),fixture((String)row.get("buyer"),"300000000000013"),
            new UnsignedUblMapper.Identity(identity.uuid(),identity.counter(),identity.previousHash(),
                invoice.issueTime().atZone(ZoneOffset.UTC).toLocalDate(),"10"),
            new UnsignedUblMapper.Options(false,(String)row.get("original"),(String)row.get("note_reason")));
        Path dir=Files.createTempDirectory(Path.of("/tmp"),"ubl-");
        Path raw=dir.resolve("input.xml"),signed=dir.resolve("signed.xml"),result=dir.resolve("report.json");
        try{
            Files.writeString(raw,xml);
            var command=new ProcessBuilder("python3",System.getenv("ZATCA_WRAPPER"),"--sdk",System.getenv("ZATCA_SDK_HOME"),
                "--previous-hash",identity.previousHash(),"--java",System.getenv("ZATCA_JAVA"),"--xml",raw.toString(),"--signed-output",signed.toString(),"--report",result.toString());
            command.environment().keySet().retainAll(Set.of("HOME","PATH","TMPDIR","LANG"));
            command.environment().put("TMPDIR","/tmp");
            var process=command.redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if(!process.waitFor(250,TimeUnit.SECONDS)){
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();throw new IllegalStateException("Local SDK timeout");
            }
            if(!Files.exists(result)){
                String errors=new String(process.getErrorStream().readAllBytes());
                if(errors.contains("Diagnostic "))throw new IllegalStateException("SDK signing failed "+errors.substring(errors.lastIndexOf("Diagnostic ")).lines().findFirst().orElse(""));
                throw new IllegalStateException(
                    errors.contains("invoice digest")?"Missing digest":"SDK execution failed with exit "+process.exitValue());
            }
            var report=json.readTree(result.toFile());
            byte[] bytes=Files.readAllBytes(signed);
            String hash=LocalSimulationVault.sha256(bytes);
            if(!hash.equals(report.path("xmlSha256").asText()) ||
               !"e0a250bf8871d085ef616ad9865dae70a19c2d3a83d40517a8808561bf403bf2".equals(report.path("cliSha256").asText()))
                throw new IllegalStateException("Unexpected SDK evidence");
            boolean passed=process.exitValue()==0 && "LOCAL_SDK_PASSED".equals(report.path("assessment").asText());
            var reportId=reports.record(entity,id,report.path("sdkCli").asText(),report.path("cliSha256").asText(),hash,passed);
            db.update("update local_sdk_report set stages=?::jsonb,rule_codes=?::jsonb where id=?",
                report.path("stages").toString(),report.path("rules").toString(),reportId);
            if(!passed){
                db.update("delete from local_document_identity where entity_id=? and invoice_id=? and document_hash is null",entity,id);
                db.update("update local_document_chain set pending_invoice_id=null where entity_id=? and device_id=? and pending_invoice_id=?",entity,entity,id);
                return;
            }
            var encrypted=vault.seal(entity,id,bytes);
            db.update("insert into invoice_archive values(?,?,?,?,?,?,now())",UUID.randomUUID(),entity,id,encrypted.nonce(),encrypted.ciphertext(),hash);
            chain.complete(entity,entity,id,report.path("documentHash").asText());
        }finally{
            for(Path file:List.of(raw,signed,result,dir))Files.deleteIfExists(file);
        }
    }
}
