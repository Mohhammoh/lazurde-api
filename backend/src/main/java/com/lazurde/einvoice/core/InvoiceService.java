package com.lazurde.einvoice.core;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import static com.lazurde.einvoice.core.InvoiceDtos.*;

@Service @Profile("core")
public class InvoiceService {
    private static final BigDecimal HUNDRED=new BigDecimal("100");
    private final JdbcTemplate db; private final UserRepository users; private final ObjectMapper mapper; private final AuditRepository audits;
    public InvoiceService(JdbcTemplate db,UserRepository users,ObjectMapper mapper,AuditRepository audits){this.db=db;this.users=users;this.mapper=mapper;this.audits=audits;}
    private AppUser actor(Jwt jwt){return users.findByIssuerAndSubject(jwt.getIssuer().toString(),jwt.getSubject()).filter(u->u.enabled).orElseThrow(()->new AccessDeniedException("Account has no active access grant"));}
    private AppUser authorize(Jwt jwt,UUID entity,String permission){var u=actor(jwt);if(!u.platformAdmin&&!users.hasPermission(u.id,entity,permission))throw new AccessDeniedException("Entity access denied");return u;}
    void authorizeIntake(Jwt jwt,UUID entity){authorize(jwt,entity,"ENTITY_WRITE");}
    private static BigDecimal money(BigDecimal v){return v.setScale(2,RoundingMode.HALF_UP);}
    private static BigDecimal rate(InvoiceDtos.LineInput l){return l.taxCategory().equals("S")?l.taxRate():BigDecimal.ZERO;}
    private static void checkTax(InvoiceDtos.LineInput l){if(!l.taxCategory().equals("S")&&l.taxRate().compareTo(BigDecimal.ZERO)!=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Zero-rated, exempt and out-of-scope lines require a zero tax rate");if(l.taxCategory().equals("S")&&l.taxRate().compareTo(BigDecimal.ZERO)<=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Standard lines require a positive tax rate");}
    private static void checkInput(CreateInput in){if(in.documentType()!=null&&!in.documentType().equals("INVOICE")&&in.originalInvoiceId()==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Credit and debit notes require originalInvoiceId");if((in.documentType()==null||in.documentType().equals("INVOICE"))&&in.originalInvoiceId()!=null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invoices cannot reference an original invoice");for(var l:in.lines()){checkTax(l);if(l.discount().compareTo(l.quantity().multiply(l.unitPrice()))>0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Discount cannot exceed line base");}}
    private record Calc(List<LineView> lines,List<TaxView> taxes,BigDecimal subtotal,BigDecimal taxTotal,BigDecimal grandTotal){}
    private static Calc calculate(CreateInput in){var lines=new ArrayList<LineView>();var taxMap=new LinkedHashMap<String,BigDecimal[]>();BigDecimal subtotal=BigDecimal.ZERO,taxTotal=BigDecimal.ZERO;int n=0;for(var l:in.lines()){var net=money(l.quantity().multiply(l.unitPrice()).subtract(l.discount()));var tax=money(net.multiply(rate(l)).divide(HUNDRED,8,RoundingMode.HALF_UP));var gross=net.add(tax);lines.add(new LineView(++n,l.description().strip(),l.quantity(),l.unitCode(),l.unitPrice(),l.discount(),l.taxCategory(),rate(l),net,tax,gross));var key=l.taxCategory()+"|"+rate(l).stripTrailingZeros().toPlainString();var pair=taxMap.computeIfAbsent(key,k->new BigDecimal[]{BigDecimal.ZERO,BigDecimal.ZERO});pair[0]=pair[0].add(net);pair[1]=pair[1].add(tax);subtotal=subtotal.add(net);taxTotal=taxTotal.add(tax);}var taxes=taxMap.entrySet().stream().map(e->{var p=e.getValue();var q=e.getKey().split("\\|",2);return new TaxView(q[0],new BigDecimal(q[1]),money(p[0]),money(p[1]));}).toList();return new Calc(lines,taxes,money(subtotal),money(taxTotal),money(subtotal.add(taxTotal)));}
    private static String digest(ObjectMapper m,CreateInput i){try{return hex(MessageDigest.getInstance("SHA-256").digest(m.writeValueAsBytes(i)));}catch(Exception e){throw new IllegalStateException(e);}}
    private static String hex(byte[] b){var s=new StringBuilder();for(byte x:b)s.append(String.format("%02x",x));return s.toString();}
    public record Creation(InvoiceView invoice,boolean replay){}
    @Transactional public Creation create(Jwt jwt,UUID entity,String idem,CreateInput in){if(idem==null||idem.isBlank()||idem.length()>160)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Idempotency-Key is required");var user=authorize(jwt,entity,"ENTITY_WRITE");checkInput(in);if(in.originalInvoiceId()!=null&&(in.noteReason()==null||in.noteReason().isBlank()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Adjustment reason required");
        db.queryForList("select pg_advisory_xact_lock(hashtextextended(?,0))",entity+":"+idem);
        var digest=digest(mapper,in);var existing=db.query("select payload_digest,id from invoice where entity_id=? and idempotency_key=?",(rs,n)->new Object[]{rs.getString(1),rs.getObject(2,UUID.class)},entity,idem);if(!existing.isEmpty()){var e=existing.get(0);if(!e[0].equals(digest))throw new ResponseStatusException(HttpStatus.CONFLICT,"Idempotency key was already used with another invoice payload");return new Creation(get(jwt,entity,(UUID)e[1]),true);}var calc=calculate(in);if(calc.grandTotal().precision()>19)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Total exceeds supported precision");validateReferences(entity,in);var id=UUID.randomUUID();var now=Instant.now();var type=in.documentType()==null?"INVOICE":in.documentType();var direction=in.direction()==null?"OUTBOUND":in.direction();try{db.update("insert into invoice(id,entity_id,branch_id,customer_id,document_type,direction,source_system,source_number,idempotency_key,payload_digest,original_invoice_id,issue_time,currency,subtotal,tax_total,grand_total,validation_status,regulatory_status,created_by,created_at) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",id,entity,in.branchId(),in.customerId(),type,direction,in.sourceSystem(),in.sourceNumber(),idem,digest,in.originalInvoiceId(),Timestamp.from(now),in.currency(),calc.subtotal(),calc.taxTotal(),calc.grandTotal(),"ACCEPTED","NOT_VALIDATED",user.id,Timestamp.from(now));for(var l:calc.lines())db.update("insert into invoice_item(id,entity_id,invoice_id,line_number,description,quantity,unit_code,unit_price,discount,tax_category,tax_rate,net_amount,tax_amount,gross_amount) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",UUID.randomUUID(),entity,id,l.lineNumber(),l.description(),l.quantity(),l.unitCode(),l.unitPrice(),l.discount(),l.taxCategory(),l.taxRate(),l.netAmount(),l.taxAmount(),l.grossAmount());for(var t:calc.taxes())db.update("insert into invoice_tax(id,entity_id,invoice_id,tax_category,tax_rate,taxable_amount,tax_amount) values (?,?,?,?,?,?,?)",UUID.randomUUID(),entity,id,t.taxCategory(),t.taxRate(),t.taxableAmount(),t.taxAmount());db.update("insert into processing_job(id,entity_id,invoice_id,job_type,status,available_at,attempt_count,created_at) values (?,?,?,?,?,now(),?,?)",UUID.randomUUID(),entity,id,"LOCAL_VALIDATION","PENDING",0,Timestamp.from(now));audits.save(new AuditLog(entity,user.id,"INVOICE_CREATED",id));db.update("""
            insert into invoice_snapshot(invoice_id,entity_id,issuer,buyer,branch,note_reason)
            select ?,e.id,to_jsonb(e),to_jsonb(c),to_jsonb(b),?
            from legal_entity e join customer c on c.entity_id=e.id join branch b on b.entity_id=e.id
            where e.id=? and c.id=? and b.id=?
            """,id,in.noteReason(),entity,in.customerId(),in.branchId());
        return new Creation(get(jwt,entity,id),false);}catch(DuplicateKeyException e){throw new ResponseStatusException(HttpStatus.CONFLICT,"Duplicate source number or idempotency key");}}
    private void validateReferences(UUID entity,CreateInput in){if(db.queryForObject("select count(*) from branch where entity_id=? and id=?",Integer.class,entity,in.branchId())!=1||db.queryForObject("select count(*) from customer where entity_id=? and id=?",Integer.class,entity,in.customerId())!=1)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Branch or customer is outside the selected entity");if(in.originalInvoiceId()!=null&&db.queryForObject("select count(*) from invoice where entity_id=? and id=? and document_type='INVOICE' and customer_id=? and currency=? and direction=?",Integer.class,entity,in.originalInvoiceId(),in.customerId(),in.currency(),in.direction()==null?"OUTBOUND":in.direction())!=1)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Original invoice must match customer, currency and direction");}
    public record Processing(String status,int attemptCount,String lastError,String assessment,
            String original,String reason,boolean archived,String rules){}
    public Processing processing(Jwt jwt,UUID entity,UUID invoice){
        authorize(jwt,entity,"ENTITY_READ");
        return db.query("""
            select j.status,j.attempt_count,j.last_error,r.assessment,o.source_number,s.note_reason,
                   a.id is not null,r.rule_codes::text
            from invoice i join processing_job j on j.invoice_id=i.id and j.entity_id=i.entity_id
            left join invoice_snapshot s on s.invoice_id=i.id and s.entity_id=i.entity_id
            left join invoice o on o.id=i.original_invoice_id and o.entity_id=i.entity_id
            left join local_sdk_report r on r.invoice_id=i.id and r.entity_id=i.entity_id
            left join invoice_archive a on a.invoice_id=i.id and a.entity_id=i.entity_id
            where i.entity_id=? and i.id=? and j.job_type='LOCAL_VALIDATION'
            order by r.checked_at desc limit 1
            """,(rs,n)->new Processing(rs.getString(1),rs.getInt(2),rs.getString(3),rs.getString(4),
                rs.getString(5),rs.getString(6),rs.getBoolean(7),rs.getString(8)),entity,invoice)
            .stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Invoice not found"));
    }
    public record Listing(UUID id,String sourceNumber,String documentType,String currency,BigDecimal grandTotal,
            String validationStatus,String regulatoryStatus,Instant issueTime,UUID customerId,UUID branchId,BigDecimal subtotal,BigDecimal taxTotal){}
    public PageView<Listing> search(Jwt jwt,UUID entity,int page,int size,String query,String type,String status,UUID branch,UUID customer,java.time.LocalDate from,java.time.LocalDate to,BigDecimal minimum,BigDecimal maximum,String processing){
        authorize(jwt,entity,"ENTITY_READ");
        if(page<0||size<1||size>100||query!=null&&query.length()>80
            ||type!=null&&!Set.of("INVOICE","CREDIT_NOTE","DEBIT_NOTE").contains(type)
            ||status!=null&&!Set.of("ACCEPTED","REJECTED").contains(status))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid invoice filter");
        String term=query==null?"":query.strip();
        String where=" from invoice where entity_id=? and (?='' or position(lower(?) in lower(source_number))>0) and (cast(? as varchar) is null or document_type=?) and (cast(? as varchar) is null or validation_status=?)";
        Object[] filters={entity,term,term,type,type,status,status};
        var args=new ArrayList<>(Arrays.asList(filters));
        if(branch!=null){where+=" and branch_id=?";args.add(branch);}
        if(customer!=null){where+=" and customer_id=?";args.add(customer);}
        if(from!=null){where+=" and issue_time>=?";args.add(Timestamp.from(from.atStartOfDay(java.time.ZoneOffset.UTC).toInstant()));}
        if(to!=null){where+=" and issue_time<?";args.add(Timestamp.from(to.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant()));}
        if(minimum!=null){where+=" and grand_total>=?";args.add(minimum);}
        if(maximum!=null){where+=" and grand_total<=?";args.add(maximum);}
        if(processing!=null){
            if(!Set.of("PENDING","PROCESSING","COMPLETED","DEAD_LETTER").contains(processing))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid processing filter");
            where+=" and exists(select 1 from processing_job j where j.invoice_id=invoice.id and j.entity_id=invoice.entity_id and j.status=?)";
            args.add(processing);
        }
        long total=db.queryForObject("select count(*)"+where,Long.class,args.toArray());
        args.add(size);args.add((long)page*size);

        var rows=db.query("select id,source_number,document_type,currency,grand_total,validation_status,regulatory_status,issue_time,customer_id,branch_id,subtotal,tax_total"+where+" order by created_at desc,id desc limit ? offset ?",
            (rs,n)->new Listing(rs.getObject(1,UUID.class),rs.getString(2),rs.getString(3),rs.getString(4),
                rs.getBigDecimal(5),rs.getString(6),rs.getString(7),rs.getTimestamp(8).toInstant(),
                rs.getObject(9,UUID.class),rs.getObject(10,UUID.class),rs.getBigDecimal(11),rs.getBigDecimal(12)),args.toArray());
        return new PageView<>(rows,page,size,total);
    }
    public record CurrencyTotal(String currency,long count,BigDecimal total){}
    public record Trend(String month,String currency,long count,BigDecimal vat,BigDecimal total){}
    public record JobTotal(String status,long count){}
    public record DashboardSummary(long invoiceCount,List<CurrencyTotal> totals,List<Trend> trends,List<JobTotal> jobs){}
    public DashboardSummary summary(Jwt jwt,UUID entity){
        authorize(jwt,entity,"ENTITY_READ");
        var totals=db.query("select currency,count(*),sum(case when document_type='CREDIT_NOTE' then -grand_total else grand_total end) from invoice where entity_id=? and direction='OUTBOUND' and validation_status='ACCEPTED' group by currency order by currency",
            (rs,n)->new CurrencyTotal(rs.getString(1),rs.getLong(2),rs.getBigDecimal(3)),entity);
        var trends=db.query("""
            select to_char(issue_time at time zone 'UTC','YYYY-MM'),currency,count(*),
                sum(case when document_type='CREDIT_NOTE' then -tax_total else tax_total end),
                sum(case when document_type='CREDIT_NOTE' then -grand_total else grand_total end)
            from invoice where entity_id=? and direction='OUTBOUND' and validation_status='ACCEPTED'
            group by 1,2 order by 1 desc,2 limit 24
            """,(rs,n)->new Trend(rs.getString(1),rs.getString(2),rs.getLong(3),rs.getBigDecimal(4),rs.getBigDecimal(5)),entity);
        var jobs=db.query("select status,count(*) from processing_job where entity_id=? group by status order by status",
            (rs,n)->new JobTotal(rs.getString(1),rs.getLong(2)),entity);
        return new DashboardSummary(totals.stream().mapToLong(CurrencyTotal::count).sum(),totals,trends,jobs);
    }
    @Transactional(readOnly=true) public InvoiceView get(Jwt jwt,UUID entity,UUID id){authorize(jwt,entity,"ENTITY_READ");return load(entity,id);}
    InvoiceView load(UUID entity,UUID id){var rows=db.query("select id,branch_id,customer_id,document_type,direction,source_system,source_number,currency,subtotal,tax_total,grand_total,validation_status,regulatory_status,issue_time,created_at from invoice where entity_id=? and id=?",(rs,n)->new Object[]{rs.getObject(1,UUID.class),rs.getObject(2,UUID.class),rs.getObject(3,UUID.class),rs.getString(4),rs.getString(5),rs.getString(6),rs.getString(7),rs.getString(8),rs.getBigDecimal(9),rs.getBigDecimal(10),rs.getBigDecimal(11),rs.getString(12),rs.getString(13),rs.getTimestamp(14).toInstant(),rs.getTimestamp(15).toInstant()},entity,id);if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Invoice not found");var r=rows.get(0);var lines=db.query("select line_number,description,quantity,unit_code,unit_price,discount,tax_category,tax_rate,net_amount,tax_amount,gross_amount from invoice_item where entity_id=? and invoice_id=? order by line_number",(rs,n)->new LineView(rs.getInt(1),rs.getString(2),rs.getBigDecimal(3),rs.getString(4),rs.getBigDecimal(5),rs.getBigDecimal(6),rs.getString(7),rs.getBigDecimal(8),rs.getBigDecimal(9),rs.getBigDecimal(10),rs.getBigDecimal(11)),entity,id);var taxes=db.query("select tax_category,tax_rate,taxable_amount,tax_amount from invoice_tax where entity_id=? and invoice_id=? order by tax_category,tax_rate",(rs,n)->new TaxView(rs.getString(1),rs.getBigDecimal(2),rs.getBigDecimal(3),rs.getBigDecimal(4)),entity,id);return new InvoiceView((UUID)r[0],entity,(UUID)r[1],(UUID)r[2],(String)r[3],(String)r[4],(String)r[5],(String)r[6],(String)r[7],(BigDecimal)r[8],(BigDecimal)r[9],(BigDecimal)r[10],(String)r[11],(String)r[12],(Instant)r[13],(Instant)r[14],lines,taxes);}
}
