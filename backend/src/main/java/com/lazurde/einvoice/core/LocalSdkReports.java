package com.lazurde.einvoice.core;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.UUID;

/** Internal evidence storage. Regulatory status is never changed by local checks. */
@Service @Profile("core")
public class LocalSdkReports {
    private final JdbcTemplate db;
    public LocalSdkReports(JdbcTemplate db){this.db=db;}
    @Transactional public UUID record(UUID entity,UUID invoice,String version,String sdkHash,String xmlHash,boolean passed){
        if(version==null || version.isBlank() || version.length()>40 || sdkHash==null || xmlHash==null
            || !sdkHash.matches("[a-f0-9]{64}") || !xmlHash.matches("[a-f0-9]{64}"))
            throw new IllegalArgumentException("SDK version and SHA-256 fingerprints required");
        var id=UUID.randomUUID();
        db.update("insert into local_sdk_report(id,entity_id,invoice_id,sdk_version,sdk_sha256,xml_sha256,assessment,checked_at) values (?,?,?,?,?,?,?,?)",
            id,entity,invoice,version,sdkHash,xmlHash,passed?"LOCAL_SDK_PASSED":"LOCAL_SDK_NOT_PASSED",Timestamp.from(Instant.now()));
        return id;
    }
}
