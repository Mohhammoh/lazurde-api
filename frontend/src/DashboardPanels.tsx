import {cloneElement,isValidElement,useEffect,useState,type FormEvent,type ReactElement,type ReactNode} from 'react';
import {api,downloadFile,openFile} from './auth';
import type {Text} from './dashboardText';
import type {Entity,Branch,Customer} from './Workspace';

type Page<T>={items:T[];page:number;size:number;total:number};
type Invoice={id:string;sourceNumber:string;documentType:string;currency:string;subtotal:number;taxTotal:number;grandTotal:number;validationStatus:string;regulatoryStatus:string;lines:{lineNumber:number;description:string;quantity:number;netAmount:number;taxAmount:number}[]};
type Member={userId:string;subject:string;displayName:string;role:string};
type Pref={language:'en'|'ar';theme:'light'|'dark';timezone:string};
type Props={entity:Entity;t:Text};
const path=(id:string)=>`/legal-entities/${id}`;
export function useData<T>(url:string|null,revision=0){
  const [data,setData]=useState<T|null>(null),[error,setError]=useState('');
  useEffect(()=>{let active=true;setData(null);setError('');
    if(url)api<T>(url).then(v=>{if(active)setData(v);}).catch(e=>{if(active)setError(e.message);});
    return()=>{active=false;};
  },[url,revision]);
  return {data,error};
}
function useDirectory<T>(base:string,revision:number,label:string,t:Text){
  const [page,setPage]=useState(0),[query,setQuery]=useState('');
  const resource=useData<Page<T>>(base+'?size=50&page='+page+'&query='+encodeURIComponent(query),revision);
  const controls=<div className="directory-search">
    <input aria-label={label+' · '+t.name} placeholder={label+' · '+t.name} value={query} maxLength={100}
      onChange={e=>{setQuery(e.target.value);setPage(0);}}/>
    {resource.data&&resource.data.total>50&&<Pager page={page} size={50} total={resource.data.total} t={t} setPage={setPage}/>}
  </div>;
  return {...resource,controls};
}
function useTask(){
  const [error,setError]=useState(''),[busy,setBusy]=useState(false),[revision,setRevision]=useState(0);
  async function run(fn:()=>Promise<unknown>){setBusy(true);setError('');try{await fn();setRevision(r=>r+1);}
    catch(e){setError(e instanceof Error?e.message:'Request failed');}finally{setBusy(false);}}
  return {error,busy,revision,run};
}
function ErrorMessage({error}:{error:string}){return error?<p role="alert" className="dash-error">{error}</p>:null;}
function Field({label,children}:{label:string;children:ReactNode}){
  return <label className="dash-field"><span>{label}</span>{isValidElement(children)
    ?cloneElement(children as ReactElement<{'aria-label':string}>,{'aria-label':label}):children}</label>;
}
function Pager({page,total,size,setPage,t}:{page:number;total:number;size:number;setPage:(p:number)=>void;t:Text}){
  return <div className="dash-pager"><button type="button" disabled={!page} onClick={()=>setPage(page-1)}>{t.previous}</button>
    <span>{t.page} {page+1} / {Math.max(1,Math.ceil(total/size))}</span>
    <button type="button" disabled={(page+1)*size>=total} onClick={()=>setPage(page+1)}>{t.next}</button></div>;
}
function Analytics({data,t}:{data:{invoiceCount:number;trends?:{month:string;currency:string;count:number;vat:number;total:number}[];jobs?:{status:string;count:number}[];totals:{currency:string;count:number;total:number}[]}|null;t:Text}){
  const ar=t.language==='English', [metric,setMetric]=useState<'total'|'vat'|'count'>('total'), [period,setPeriod]=useState<6|12|24>(12);
  const allTrends=data?.trends??[], trends=allTrends.slice(-period), jobs=data?.jobs??[], totalInvoices=data?.invoiceCount??0;
  const maxValue=Math.max(1,...trends.map(x=>metric==='vat'?x.vat:metric==='count'?x.count:x.total)), maxJobs=Math.max(1,...jobs.map(x=>x.count));
  const totals=data?.totals??[], gross=totals.reduce((sum,x)=>sum+x.total,0), vat=trends.reduce((sum,x)=>sum+x.vat,0);
  const dead=jobs.find(x=>x.status==='DEAD_LETTER')?.count??0, completed=jobs.find(x=>x.status==='COMPLETED')?.count??0;
  return <section className="dash-card analytics-card">
    <div className="analytics-toolbar"><div><h2>{ar?'التحليلات والأداء':'Analytics & performance'}</h2><p className="dash-muted">{ar?'تقرير تفاعلي للفواتير والمعالجة المحلية':'Interactive report for invoice activity and local processing'}</p></div><div className="analytics-slicers">
      <label>{ar?'الفترة':'Period'}<select value={period} onChange={e=>setPeriod(Number(e.target.value) as 6|12|24)}><option value="6">6 {ar?'أشهر':'months'}</option><option value="12">12 {ar?'شهراً':'months'}</option><option value="24">24 {ar?'شهراً':'months'}</option></select></label>
      <label>{ar?'المقياس':'Measure'}<select value={metric} onChange={e=>setMetric(e.target.value as 'total'|'vat'|'count')}><option value="total">{ar?'المبيعات':'Sales'}</option><option value="vat">{ar?'الضريبة':'VAT'}</option><option value="count">{ar?'عدد الفواتير':'Invoice count'}</option></select></label>
    </div></div>
    <div className="analytics-kpis">
      <article><small>{ar?'إجمالي القيمة':'Gross value'}</small><strong>{gross.toFixed(2)}</strong><span>{totals[0]?.currency??'SAR'}</span></article>
      <article><small>{ar?'ضريبة القيمة المضافة':'VAT tracked'}</small><strong>{vat.toFixed(2)}</strong><span>{totals[0]?.currency??'SAR'}</span></article>
      <article><small>{ar?'معدل الإكمال':'Completion'}</small><strong>{totalInvoices?Math.round(completed/totalInvoices*100):0}%</strong><span>{completed} / {totalInvoices}</span></article>
      <article><small>{ar?'تحتاج مراجعة':'Needs review'}</small><strong className={dead?'analytics-warning':''}>{dead}</strong><span>{ar?'محاولات متوقفة':'dead-letter jobs'}</span></article>
    </div>
    <div className="analytics-grid">
      <div className="analytics-panel analytics-visual"><div className="analytics-visual-head"><h3>{ar?'الاتجاه الشهري':'Monthly trend'}</h3><span>{metric==='total'?(ar?'المبيعات':'Sales'):metric==='vat'?(ar?'الضريبة':'VAT'):(ar?'الفواتير':'Invoices')}</span></div>
        {trends.length?<div className="analytics-bars" role="img" aria-label={ar?'رسم المبيعات الشهرية':'Monthly sales chart'}>
          {trends.slice().reverse().map(x=><div className="analytics-bar-group" key={x.month+x.currency}>
            <div className="analytics-bar" style={{height:Math.max(8,(metric==='vat'?x.vat:metric==='count'?x.count:x.total)/maxValue*100)+'%'}} title={x.month}></div>
            <small>{x.month.slice(5)}</small><span>{(metric==='vat'?x.vat:metric==='count'?x.count:x.total).toFixed(0)}</span>
          </div>)}
        </div>:<p className="dash-muted">{data?t.noResults:t.loading}</p>}
      </div>
      <div className="analytics-panel analytics-visual"><div className="analytics-visual-head"><h3>{ar?'حالة المعالجة':'Processing status'}</h3><span>{totalInvoices} {ar?'فاتورة':'invoices'}</span></div>
        <div className="analytics-donut-wrap"><div className="analytics-donut" style={{background:'conic-gradient(var(--accent) '+(totalInvoices?completed/totalInvoices*360:0)+'deg, var(--gold) '+(totalInvoices?completed/totalInvoices*360:0)+'deg '+(totalInvoices?(totalInvoices-dead)/totalInvoices*360:0)+'deg, #b35b28 '+(totalInvoices?(totalInvoices-dead)/totalInvoices*360:0)+'deg)'}}><span>{totalInvoices?Math.round(completed/totalInvoices*100):0}%</span></div><div className="analytics-legend"><span><i className="legend-complete"></i>{ar?'مكتملة':'Completed'} <b>{completed}</b></span><span><i className="legend-warning"></i>{ar?'تحتاج مراجعة':'Needs review'} <b>{dead}</b></span></div></div>
        {jobs.length?jobs.map(j=><div className="analytics-status" key={j.status}><div><span>{j.status}</span><b>{j.count}</b></div><div className="analytics-track"><i style={{width:j.count/maxJobs*100+'%'}}></i></div></div>):<p className="dash-muted">{data?t.noResults:t.loading}</p>}
      </div>
    </div>
    <div className="analytics-insight"><strong>{ar?'التحليل':'Insight'}</strong><span>{dead?(ar?dead+' فواتير تحتاج إلى مراجعة بسبب فشل المعالجة المحلية.':dead+' invoice'+(dead===1?'':'s')+' need review because local processing failed.'):(ar?'لا توجد فواتير متوقفة حالياً.':'No dead-letter invoices currently require review.')}</span></div>
    <div className="analytics-table-wrap"><h3>{ar?'ملخص العملات':'Currency summary'}</h3><table><thead><tr><th>{ar?'العملة':'Currency'}</th><th>{ar?'الفواتير':'Invoices'}</th><th>{ar?'الإجمالي':'Total'}</th></tr></thead><tbody>{totals.map(x=><tr key={x.currency}><td>{x.currency}</td><td>{x.count}</td><td>{x.total.toFixed(2)}</td></tr>)}</tbody></table></div>
  </section>;
}
export function Overview({entity,t}:Props){
  const {data,error}=useData<{invoiceCount:number;trends?:{month:string;currency:string;count:number;vat:number;total:number}[];jobs?:{status:string;count:number}[];totals:{currency:string;count:number;total:number}[]}>(path(entity.id)+'/dashboard');
  return <><ErrorMessage error={error}/><div className="dash-metrics">
    <article><small>{t.count}</small><strong>{data?.invoiceCount??'—'}</strong></article>
    <article><small>{t.scope}</small><strong className="dash-small">{entity.name}</strong></article></div>
    <Analytics data={data} t={t}/>
    <section className="dash-card"><h2>{t.totals}</h2>{data?.totals.length?data.totals.map(x=><p key={x.currency}><b>{x.total.toFixed(2)} {x.currency}</b> · {x.count} {t.invoices}</p>):<p>{data?t.noResults:t.loading}</p>}</section>
    <section className="dash-card"><h2>{t.language==='English'?'حالة المعالجة المحلية':'Local processing'}</h2>
      {data?.jobs?.map(j=><div className="dash-item" key={j.status}><span>{j.status} · {j.count}</span>
        <progress max={Math.max(1,data.jobs!.reduce((a,b)=>a+b.count,0))} value={j.count} aria-label={j.status}/></div>)}
    </section>
    <section className="dash-card"><h2>{t.language==='English'?'المبيعات الشهرية والضريبة':'Monthly sales and VAT'}</h2>
      {data?.trends?.map(x=><div key={x.month+x.currency} className="dash-item"><span>{x.month} · {x.count} {t.invoices}</span>
        <strong>{x.total.toFixed(2)} {x.currency} · VAT {x.vat.toFixed(2)}</strong></div>)}</section></>;
}
export function Invoices({entity,t}:Props){
  const root=path(entity.id),task=useTask();
  const [page,setPage]=useState(0),[query,setQuery]=useState(''),[type,setType]=useState(''),[status,setStatus]=useState('');
  const [filters,setFilters]=useState<Record<string,string>>({query:'',type:'',status:''}),[selected,setSelected]=useState<string|null>(null),[creating,setCreating]=useState(false);
  const params=new URLSearchParams({page:String(page),size:'20'});
  for(const [key,value] of Object.entries(filters))if(value)params.set(key,value);
  const list=useData<Page<Invoice>>(root+'/invoices?'+params,task.revision);
  const detail=useData<Invoice>(selected?root+'/invoices/'+selected:null,task.revision);
  const branches=useDirectory<Branch>(root+'/branches',task.revision,t.branches,t);
  const customers=useDirectory<Customer>(root+'/customers',task.revision,t.customers,t);
  const integration=useData<{simulationEnabled:boolean}>(root+'/dashboard/integration');
  const delivery=useData<{mode:string;status:string;reason:string|null;environment:string}>(selected&&integration.data?.simulationEnabled?root+'/dashboard/invoices/'+selected+'/delivery':null,task.revision);
  const [rows,setRows]=useState([0]),[documentType,setDocumentType]=useState('INVOICE'),[originalQuery,setOriginalQuery]=useState('');
  const note=documentType!=='INVOICE';
  const originals=useData<Page<Invoice>>(creating&&note?root+'/invoices?type=INVOICE&size=50&query='+encodeURIComponent(originalQuery):null);
  const processing=useData<{status:string;attemptCount:number;lastError:string|null;assessment:string|null;original:string|null;reason:string|null;archived:boolean;rules:string|null}>(selected?root+'/invoices/'+selected+'/processing':null,task.revision);
  const ar=t.language==='English';
  function simulate(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const values=new FormData(e.currentTarget);
    void task.run(()=>api(root+'/simulation/invoices/'+selected+'/submit','POST',{mode:values.get('mode'),scenario:values.get('scenario')}));
  }
  function search(e:FormEvent<HTMLFormElement>){e.preventDefault();setPage(0);
    const next:Record<string,string>={query,type,status};
    new FormData(e.currentTarget).forEach((v,k)=>{if(v)next[k]=String(v);});
    setFilters(next);}
  function create(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const f=new FormData(e.currentTarget);
    const source=String(f.get('source'));
    void task.run(async()=>{
      const result=await api<Invoice>(root+'/invoices','POST',{branchId:f.get('branch'),customerId:f.get('customer'),
        sourceSystem:'DASHBOARD',sourceNumber:source,currency:f.get('currency'),documentType:f.get('type'),
        originalInvoiceId:f.get('original')||null,noteReason:f.get('reason')||null,
        lines:rows.map((_,i)=>({description:f.getAll('description')[i],quantity:f.getAll('quantity')[i],
          unitCode:'PCE',unitPrice:f.getAll('price')[i],discount:f.getAll('discount')[i],taxCategory:f.getAll('category')[i],taxRate:f.getAll('tax')[i]}))},
        {'Idempotency-Key':entity.id+':'+source});
      document.querySelector<HTMLFormElement>('.dash-filters')?.reset();setRows([0]);setDocumentType("INVOICE");setOriginalQuery("");setCreating(false);setSelected(result.id);setPage(0);setFilters({query:'',type:'',status:''});setQuery('');setType('');setStatus('');
    });
  }
  return <><ErrorMessage error={task.error||originals.error||list.error||detail.error||branches.error||customers.error}/>
    <section className="dash-card"><div className="dash-row"><h2>{t.invoices}</h2><button className="dash-primary" onClick={()=>setCreating(!creating)}>{creating?t.cancel:t.create}</button></div>
      <form className="dash-filters" onSubmit={search}>
        <Field label={t.search}><input value={query} maxLength={80} onChange={e=>setQuery(e.target.value)}/></Field>
        <Field label={t.type}><select value={type} onChange={e=>setType(e.target.value)}><option value="">{t.all}</option><option value="INVOICE">{t.invoice}</option><option value="CREDIT_NOTE">{t.credit}</option><option value="DEBIT_NOTE">{t.debit}</option></select></Field>
        <Field label={t.status}><select value={status} onChange={e=>setStatus(e.target.value)}><option value="">{t.all}</option><option value="ACCEPTED">{t.accepted}</option><option value="REJECTED">{t.rejected}</option></select></Field>
        <details><summary>{ar?'خيارات إضافية':'More filters'}</summary>
          <Field label={ar?'من':'From (UTC)'}><input name="from" type="date"/></Field>
          <Field label={ar?'إلى':'To (UTC)'}><input name="to" type="date"/></Field>
          <Field label={ar?'الحد الأدنى':'Minimum'}><input name="minimum" type="number" step=".01"/></Field>
          <Field label={ar?'الحد الأعلى':'Maximum'}><input name="maximum" type="number" step=".01"/></Field>
          <Field label={t.branch+" · "+t.all}><select name="branch"><option value="">{t.all}</option>{branches.data?.items.map(v=><option key={v.id} value={v.id}>{v.name}</option>)}</select></Field>
          <Field label={t.customer+" · "+t.all}><select name="customer"><option value="">{t.all}</option>{customers.data?.items.map(v=><option key={v.id} value={v.id}>{v.name}</option>)}</select></Field>
          <Field label={ar?'المعالجة':'Processing'}><select name="processing"><option value="">{t.all}</option><option>PENDING</option><option>PROCESSING</option><option>COMPLETED</option><option>DEAD_LETTER</option></select></Field>
        </details>
        <button type="submit">{t.view}</button>
      </form>
      {creating&&<form className="dash-form" onSubmit={create}>
        <Field label={t.source}><input name="source" required maxLength={80}/></Field>
        <Field label={t.type}><select name="type" value={documentType} onChange={e=>setDocumentType(e.target.value)}><option value="INVOICE">{t.invoice}</option><option value="CREDIT_NOTE">{t.credit}</option><option value="DEBIT_NOTE">{t.debit}</option></select></Field>
        {note&&<>
          <Field label={t.original+" · "+t.search}><input maxLength={80} value={originalQuery} onChange={e=>setOriginalQuery(e.target.value)}/></Field>
          <Field label={t.original}><select name="original" required><option value="">{t.original}</option>
            {originals.data?.items.map(i=><option key={i.id} value={i.id}>{i.sourceNumber} · {i.currency}</option>)}</select></Field>
          <Field label={t.note}><input name="reason" maxLength={500} required pattern=".*\S.*"/></Field>
        </>}
        {branches.controls}<Field label={t.branch}><select name="branch" required><option value="">{t.branch}</option>{branches.data?.items.map(b=><option key={b.id} value={b.id}>{b.name}</option>)}</select></Field>
        {customers.controls}<Field label={t.customer}><select name="customer" required><option value="">{t.customer}</option>{customers.data?.items.map(c=><option key={c.id} value={c.id}>{c.name}</option>)}</select></Field>
        <Field label={t.currency}><select name="currency"><option>SAR</option><option>AED</option></select></Field>
        {rows.map((key,index)=><fieldset key={key} className="invoice-line"><legend>{t.lines} {index+1}</legend>
          <Field label={t.description}><input name="description" required maxLength={500}/></Field>
          <Field label={t.quantity}><input name="quantity" type="number" min="0.000001" step="0.000001" defaultValue="1" required/></Field>
          <Field label={t.price}><input name="price" type="number" min="0" step="0.000001" required/></Field>
          <Field label={ar?'الخصم':'Discount'}><input name="discount" type="number" min="0" step="0.000001" defaultValue="0" required/></Field>
          <Field label={ar?'الفئة الضريبية':'Tax category'}><select name="category" onChange={e=>{
            const rate=e.target.closest('fieldset')?.querySelector<HTMLInputElement>('input[name=tax]');
            if(rate){rate.value=e.target.value==='S'?'15':'0';rate.readOnly=e.target.value!=='S';}
          }}><option>S</option><option>Z</option><option>E</option><option>O</option></select></Field>
          <Field label={t.tax}><input name="tax" type="number" min="0" max="100" step="0.0001" defaultValue="15" required/></Field>
          {rows.length>1&&<button type="button" onClick={()=>setRows(rows.filter(v=>v!==key))}>{ar?'حذف البند':'Remove line'}</button>}
        </fieldset>)}
        <button type="button" disabled={rows.length>=200} onClick={()=>setRows([...rows,Math.max(...rows)+1])}>{ar?'إضافة بند':'Add line'}</button>
        <button className="dash-primary" disabled={task.busy}>{t.save}</button>
      </form>}
      <div className="dash-table"><table><thead><tr><th>{t.source}</th><th>{t.type}</th><th>{t.total}</th><th>{t.regulatory}</th><th>{t.details}</th></tr></thead>
        <tbody>{list.data?.items.map(i=><tr key={i.id}><td>{i.sourceNumber}</td><td>{i.documentType}</td><td>{i.grandTotal.toFixed(2)} {i.currency}</td><td><span className="dash-tag">{i.regulatoryStatus}</span></td><td><button onClick={()=>setSelected(i.id)}>{t.view}</button></td></tr>)}</tbody></table></div>
      {list.data?.total===0&&<p>{t.noResults}</p>}{list.data&&<Pager page={page} size={20} total={list.data.total} setPage={setPage} t={t}/>}
    </section>
    {selected&&detail.data&&<section className="dash-card"><div className="dash-row"><h2>{detail.data.sourceNumber}</h2><button onClick={()=>setSelected(null)}>{t.cancel}</button></div>
      <p>{t.subtotal} {detail.data.subtotal.toFixed(2)} · {t.tax} {detail.data.taxTotal.toFixed(2)} · {t.total} {detail.data.grandTotal.toFixed(2)} {detail.data.currency}</p>
      {detail.data.lines.map(l=><p key={l.lineNumber}>{l.description} · {l.quantity} · {l.netAmount.toFixed(2)}</p>)}
      <ErrorMessage error={processing.error}/>
      {processing.data&&<div><p>{ar?'المعالجة المحلية':'Local processing'} · {processing.data.status} · {processing.data.attemptCount}
        {processing.data.lastError&&' · '+processing.data.lastError}</p>
        {processing.data.original&&<p>{t.original} · {processing.data.original} · {processing.data.reason}</p>}
        <p>SDK · {processing.data.assessment??(ar?'لم يتم التحقق':'Unchecked')} {processing.data.rules!=='[]'&&processing.data.rules}</p>
        <button onClick={()=>void task.run(async()=>{})}>{t.refresh}</button></div>}
      {delivery.data?.status&&<p><span className="dash-tag">{t.simulated}</span> {delivery.data.mode} · {delivery.data.status}
        {delivery.data.reason&&` · ${delivery.data.reason}`}</p>}
      {integration.data?.simulationEnabled&&processing.data?.archived&&delivery.data&&!delivery.data.status&&
        <form className="dash-row" onSubmit={simulate}>
          <select name="mode" aria-label={t.type}><option>CLEARANCE</option><option>REPORTING</option></select>
          <select name="scenario" aria-label={t.result}><option>ACCEPT</option><option>REJECT</option><option>TIMEOUT</option></select>
          <button disabled={task.busy}>{ar?'تشغيل المحاكاة المحلية':'Run local simulation'}</button>
        </form>}
      {delivery.data?.status==='SIMULATED_UNKNOWN'&&<button disabled={task.busy} onClick={()=>void task.run(()=>api(root+'/simulation/invoices/'+selected+'/reconcile','POST'))}>{t.reconcile} · {t.simulated}</button>}
      <div className="dash-row"><button onClick={()=>void task.run(()=>openFile(root+'/invoices/'+selected+'/preview.pdf'))}>{t.preview}</button>
      {integration.data?.simulationEnabled&&processing.data?.archived&&<button onClick={()=>void task.run(()=>downloadFile(root+'/simulation/invoices/'+selected+'/archive','invoice.xml'))}>{t.xml}</button>}</div>
    </section>}
  </>;
}
export function MasterData({entity,t,admin}:{entity:Entity;t:Text;admin:boolean}){
  const root=path(entity.id),task=useTask();
  const branches=useDirectory<Branch>(root+'/branches',task.revision,t.branches,t);
  const customers=useDirectory<Customer>(root+'/customers',task.revision,t.customers,t);
  const detail=useData<Entity&{taxIdentifier?:string}>(root,task.revision);
  const [mode,setMode]=useState<'branch'|'customer'|'entity'|null>(null),[edit,setEdit]=useState<string|null>(null);
  function submit(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const f=new FormData(e.currentTarget);
    void task.run(async()=>{
      if(mode==='entity')await api(root,'PUT',{organizationId:entity.organizationId,code:f.get('code'),name:f.get('name'),country:f.get('country'),taxIdentifier:f.get('taxId')||null});
      else if(mode){
        const resource=mode==='branch'?'branches':'customers';
        const body=mode==='branch'?{code:f.get('code'),name:f.get('name')}:{externalCode:f.get('code'),name:f.get('name'),taxIdentifier:f.get('taxId')||null};
        await api(root+'/'+resource+(edit?'/'+edit:''),edit?'PUT':'POST',body);
      }
      setMode(null);setEdit(null);
    });
  }
  function open(m:'branch'|'customer'|'entity',id:string|null=null){setMode(m);setEdit(id);}
  const initial=mode==='branch'?branches.data?.items.find(b=>b.id===edit):mode==='customer'?customers.data?.items.find(c=>c.id===edit):detail.data;
  const code=initial&&'code' in initial?initial.code:initial&&'externalCode' in initial?initial.externalCode:'';
  return <><ErrorMessage error={task.error||branches.error||customers.error||detail.error}/>
    <section className="dash-card"><div className="dash-row"><h2>{entity.name}</h2><button onClick={()=>open('entity')}>{t.updateEntity}</button></div>
      <p>{entity.code} · {entity.country}</p></section>
    <div className="dash-columns"><section className="dash-card"><div className="dash-row"><h2>{t.branches}</h2><button onClick={()=>open('branch')}>{t.addBranch}</button></div>
      {branches.controls}{branches.data?.items.map(b=><div className="dash-item" key={b.id}><span>{b.code} · {b.name}</span><button onClick={()=>open('branch',b.id)}>{t.view}</button></div>)}</section>
      <section className="dash-card"><div className="dash-row"><h2>{t.customers}</h2><button onClick={()=>open('customer')}>{t.addCustomer}</button></div>
      {customers.controls}{customers.data?.items.map(c=><div className="dash-item" key={c.id}><span>{c.externalCode} · {c.name}</span><button onClick={()=>open('customer',c.id)}>{t.view}</button></div>)}</section></div>
    {mode&&<section className="dash-card"><h2>{mode==='entity'?t.updateEntity:mode==='branch'?t.branches:t.customers}</h2>
      <form key={mode+edit+String(!!initial)} className="dash-form" onSubmit={submit}>
        <Field label={t.code}><input name="code" required defaultValue={mode==='entity'?entity.code:edit?code:''} pattern="[A-Z0-9_-]{1,40}"/></Field>
        <Field label={t.name}><input name="name" required maxLength={200} defaultValue={mode==='entity'?entity.name:edit?initial?.name:''}/></Field>
        {mode==='entity'&&<Field label={t.country}><select name="country" defaultValue={entity.country}><option>SA</option><option>AE</option></select></Field>}
        {mode!=='branch'&&<Field label={t.taxId}><input name="taxId" maxLength={40} defaultValue={initial&&'taxIdentifier' in initial?initial.taxIdentifier??'':''}/></Field>}
        <button className="dash-primary" disabled={task.busy||!!edit&&!initial||mode==="entity"&&!detail.data}>{t.save}</button><button type="button" onClick={()=>setMode(null)}>{t.cancel}</button>
      </form></section>}
    {admin&&<p className="dash-muted">{t.readOnly}</p>}
  </>;
}
export function Access({entity,t}:Props){
  const root=path(entity.id),task=useTask(),members=useData<Member[]>(root+'/members',task.revision);
  function grant(e:FormEvent<HTMLFormElement>){e.preventDefault();const f=new FormData(e.currentTarget);
    void task.run(()=>api(root+'/members','POST',{subject:f.get('subject'),displayName:f.get('name'),role:f.get('role')}));}
  return <section className="dash-card"><h2>{t.access}</h2><ErrorMessage error={task.error||members.error}/>
    {members.data?.map(m=><div className="dash-item" key={m.userId+m.role}><span>{m.displayName} · {m.role}</span>
      <button disabled={task.busy} onClick={()=>void task.run(()=>api(root+'/members/'+m.userId+'/'+m.role,'DELETE'))}>{t.revoke}</button></div>)}
    <form className="dash-form" onSubmit={grant}>
      <Field label={t.subject}><input name="subject" required maxLength={200}/></Field>
      <Field label={t.name}><input name="name" required maxLength={200}/></Field>
      <Field label={t.role}><select name="role"><option>ENTITY_ADMIN</option><option>FINANCE</option><option>AUDITOR</option></select></Field>
      <button className="dash-primary" disabled={task.busy}>{t.grant}</button>
    </form></section>;
}
type AuditEvent={id:string;actorId:string;actorDisplayName:string;action:string;resourceId:string;occurredAt:string;result:string};
export function Audit({entity,t}:Props){
  const [page,setPage]=useState(0),[from,setFrom]=useState(''),[to,setTo]=useState('');
  const ar=t.language==='English';
  const pref=useData<Pref>(path(entity.id)+'/dashboard/preferences');
  const {data,error}=useData<Page<AuditEvent>>(path(entity.id)+`/audit-events?page=${page}&size=20&from=${from}&to=${to}`);
  function save(){
    if(!data)return;
    const href=URL.createObjectURL(new Blob([JSON.stringify(data.items,null,2)],{type:'application/json'}));
    const link=document.createElement('a');link.href=href;link.download='audit-page-'+(page+1)+'.json';link.click();
    setTimeout(()=>URL.revokeObjectURL(href),1000);
  }
  return <section className="dash-card"><h2>{t.audit}</h2><ErrorMessage error={error}/>
    <div className="dash-row">
      <Field label={ar?'من (UTC)':'From (UTC)'}><input type="date" value={from} onChange={e=>{setFrom(e.target.value);setPage(0);}}/></Field>
      <Field label={ar?'إلى (UTC)':'To (UTC)'}><input type="date" value={to} onChange={e=>{setTo(e.target.value);setPage(0);}}/></Field>
      <button onClick={save} disabled={!data?.items.length}>{ar?'تصدير الصفحة':'Export page'}</button>
    </div>
    <div className="dash-table"><table><thead><tr><th>{t.action}</th><th>{ar?'المستخدم':'User'}</th><th>{ar?'معرّف المستخدم':'User ID'}</th><th>{ar?'معرّف السجل':'Resource ID'}</th><th>{t.time}</th><th>{t.result}</th></tr></thead>
      <tbody>{data?.items.map(a=><tr key={a.id}><td>{a.action}</td><td><strong>{a.actorDisplayName}</strong></td><td className="audit-id">{a.actorId}</td><td className="audit-id">{a.resourceId}</td><td>{new Date(a.occurredAt).toLocaleString(ar?'ar':'en',{timeZone:pref.data?.timezone||'Asia/Riyadh'})}</td><td>{a.result}</td></tr>)}</tbody></table></div>
    {data?.total===0&&<p>{t.noResults}</p>}{data&&<Pager page={page} total={data.total} size={20} setPage={setPage} t={t}/>}</section>;
}
export function Integrations({entity,t}:Props){
  const {data,error}=useData<{simulationEnabled:boolean;externalSubmissionsEnabled:boolean;regulatoryStatus:string}>(path(entity.id)+'/dashboard/integration');
  const task=useTask(),[credential,setCredential]=useState<{status:string;expiresAt:string;expiringSoon:boolean;environment:string}|null>(null);
  function loadCredential(){void task.run(async()=>setCredential(await api(path(entity.id)+'/simulation/credentials/active')));}
  return <section className="dash-card"><h2>{t.integrations}</h2><ErrorMessage error={error}/>
    {data&&<><div className="dash-item"><span>{t.simulation}</span><b>{data.simulationEnabled?t.enabled:t.disabled}</b></div>
      <div className="dash-item"><span>{t.external}</span><b>{data.externalSubmissionsEnabled?t.enabled:t.disabled}</b></div>
      <div className="dash-item"><span>{t.regulatory}</span><b>{data.regulatoryStatus}</b></div>
      <div className="dash-item"><span>ZATCA</span><b>{data.simulationEnabled?t.simulated:t.disabled}</b></div>
      <div className="dash-item"><span>UAE ASP</span><b>{t.disabled}</b></div>
      {data.simulationEnabled&&<><button onClick={loadCredential}>{t.view} · {t.simulation}</button>
        <button disabled={task.busy} onClick={()=>{if(window.confirm(t.language==='English'?'تجديد الشهادة التجريبية؟':'Replace the simulated certificate?'))void task.run(async()=>setCredential(await api(path(entity.id)+'/simulation/credentials/renew','POST')));}}>
          {t.language==='English'?'إصدار أو تجديد شهادة تجريبية':'Issue or renew simulated certificate'}</button>
        {credential&&<button onClick={()=>void task.run(()=>downloadFile(path(entity.id)+'/simulation/credentials/active/csr','synthetic.csr'))}>CSR · {t.simulated}</button>}
        <ErrorMessage error={task.error}/>{credential&&<p>{t.simulated} · {credential.status} · {new Date(credential.expiresAt).toLocaleDateString()} {credential.expiringSoon&&t.expiring}</p>}</>}</>}</section>;
}
export function Notifications({entity,t}:Props){
  const {data,error}=useData<{code:string;count:number;environment:string}[]>(path(entity.id)+'/dashboard/notifications');
  return <section className="dash-card"><h2>{t.notifications}</h2><ErrorMessage error={error}/>
    {data?.length===0&&<p>{t.noNotifications}</p>}{data?.map(n=><div className="dash-item" key={n.code}>
      <span>{n.code==='LOCAL_FAILED'?(t.language==='English'?'تعذرت المعالجة':'Local jobs needing review'):n.code==='LOCAL_BACKLOG'?(t.language==='English'?'طلبات معلقة':'Delayed jobs'):n.code==='CREDENTIAL_EXPIRING'?t.expiring:t.reconcile} · {n.count}</span><span className="dash-tag">{n.environment}</span></div>)}</section>;
}
export function Settings({entity,t,onPreferences}:{entity:Entity;t:Text;onPreferences:(p:Pref)=>void}){
  const task=useTask(),root=path(entity.id)+'/dashboard/preferences';
  const {data,error}=useData<Pref>(root,task.revision);
  function save(e:FormEvent<HTMLFormElement>){e.preventDefault();const f=new FormData(e.currentTarget);
    void task.run(async()=>{const p=await api<Pref>(root,'PUT',{language:f.get('language'),theme:f.get('theme'),timezone:f.get('timezone')});onPreferences(p);});}
  return <section className="dash-card"><h2>{t.settings}</h2><ErrorMessage error={task.error||error}/>
    {data&&<form className="dash-form" onSubmit={save} key={JSON.stringify(data)}>
      <Field label={t.languageSetting}><select name="language" defaultValue={data.language}><option value="en">English</option><option value="ar">العربية</option></select></Field>
      <Field label={t.themeSetting}><select name="theme" defaultValue={data.theme}><option value="light">{t.light}</option><option value="dark">{t.dark}</option></select></Field>
      <Field label={t.timezone}><input name="timezone" required defaultValue={data.timezone} maxLength={80}/></Field>
      <button className="dash-primary" disabled={task.busy}>{t.save}</button>
    </form>}<p className="dash-muted">{t.readOnly}</p></section>;
}
