package com.lazurde.einvoice.core;

import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Short, database-only work. Row locks release automatically on process failure. */
@Service @Profile("core") @EnableScheduling
public class ValidationWorker {
    private final JdbcTemplate db;
    public ValidationWorker(JdbcTemplate db){this.db=db;}

    @Scheduled(fixedDelayString="${local.validation.delay:1000}",initialDelayString="${local.validation.initial:5000}")
    @Transactional
    public void process(){
        var jobs=db.queryForList("""
            select id,invoice_id,entity_id,attempt_count from processing_job
            where job_type='LOCAL_VALIDATION' and ((status='PENDING' and available_at<=now()) or (status='PROCESSING' and lease_until<now()))
            order by available_at,id limit 10 for update skip locked
            """);
        for(var job:jobs){
            UUID id=(UUID)job.get("id"), invoice=(UUID)job.get("invoice_id"), entity=(UUID)job.get("entity_id");
            int attempt=(Integer)job.get("attempt_count")+1;
            String error=db.queryForObject("""
                select case when s.invoice_id is null then 'MISSING_HISTORICAL_SNAPSHOT'
                  when i.subtotal<>v.net or i.tax_total<>v.tax or i.grand_total<>v.net+v.tax
                    or v.net is null or not v.valid then 'INCONSISTENT_TOTALS' end
                from invoice i left join invoice_snapshot s on i.id=s.invoice_id and i.entity_id=s.entity_id
                cross join lateral (
                  select sum(net_amount) net,sum(tax_amount) tax,
                    bool_and(net_amount=round(quantity*unit_price-discount,2)
                      and tax_amount=round(net_amount*tax_rate/100,2)
                      and gross_amount=net_amount+tax_amount) valid
                  from invoice_item where invoice_id=i.id and entity_id=i.entity_id
                ) v where i.id=? and i.entity_id=?
                """,String.class,invoice,entity);
            String status=error==null?"COMPLETED":attempt>=3?"DEAD_LETTER":"PENDING";
            db.update("""
                update processing_job set status=?,attempt_count=?,last_error=?,lease_until=null,
                available_at=now()+interval '1 second'*(power(2,?)+random()) where id=? and entity_id=?
                """,status,attempt,error,attempt,id,entity);
            db.update("""
                insert into retry_attempt(id,job_id,attempt_number,started_at,finished_at,outcome,error_message)
                values(?,?,?,now(),clock_timestamp(),?,?)
                """,UUID.randomUUID(),id,attempt,status,error);
            if(status.equals("DEAD_LETTER") && "INCONSISTENT_TOTALS".equals(error))
                db.update("update invoice set validation_status='REJECTED' where id=? and entity_id=?",invoice,entity);
        }
    }
}
