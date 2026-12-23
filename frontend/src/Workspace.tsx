import { useEffect,useState } from 'react';
import { api,identity,initializeIdentity,signIn,signOut } from './auth';
import './workspace.css';
export type Entity={id:string;organizationId:string;code:string;name:string;country:string};
export type Branch={id:string;code:string;name:string};
export type Customer={id:string;externalCode:string;name:string;taxIdentifier?:string|null};
type Invoice={id:string;sourceNumber:string;currency:string;subtotal:number;taxTotal:number;grandTotal:number;regulatoryStatus:string};
type Me={displayName:string;platformAdmin:boolean;entities:Entity[]};
export default function Workspace(){
  const [ready,setReady]=useState(false),[me,setMe]=useState<Me|null>(null),[error,setError]=useState(''),[busy,setBusy]=useState(false);
  const [entities,setEntities]=useState<Entity[]>([]),[entity,setEntity]=useState('');
  const [branches,setBranches]=useState<Branch[]>([]),[customers,setCustomers]=useState<Customer[]>([]);
  const [invoices,setInvoices]=useState<Invoice[]>([]),[sourceNumber,setSourceNumber]=useState('POS-DEMO-001'),[quantity,setQuantity]=useState('1'),[unitPrice,setUnitPrice]=useState('100'),[taxRate,setTaxRate]=useState('15');
  async function load(){const user=await api<Me>('/me');setMe(user);setEntities(user.entities);setEntity(current=>current||user.entities[0]?.id||'');}
  useEffect(()=>{initializeIdentity().then(async authenticated=>{if(authenticated)await load();setReady(true);}).catch(()=>{setReady(true);setError('Local identity provider is unavailable. Start the core development stack.');});},[]);
  useEffect(()=>{if(!entity)return;let active=true;Promise.all([api<{items:Branch[]}>(`/legal-entities/${entity}/branches?size=100`),api<{items:Customer[]}>(`/legal-entities/${entity}/customers?size=100`)]).then(([b,c])=>{if(active){setBranches(b.items);setCustomers(c.items);}}).catch(e=>{if(active)setError(e.message);});return()=>{active=false;};},[entity]);
  useEffect(()=>{if(!entity)return;api<{items:Invoice[]}>(`/legal-entities/${entity}/invoices?size=20`).then(r=>setInvoices(r.items)).catch(e=>setError(e.message));},[entity]);
  async function action(fn:()=>Promise<void>){setBusy(true);setError('');try{await fn();}catch(e){setError(e instanceof Error?e.message:'Operation failed');}finally{setBusy(false);}}
  async function seed(){
    const orgs=await api<{id:string;code:string}[]>('/organizations');
    const org=orgs.find(o=>o.code==='SYNTH-DEMO')??await api<{id:string}>('/organizations','POST',{code:'SYNTH-DEMO',name:'Synthetic Demonstration Group'});
    let all=await api<Entity[]>('/legal-entities');
    for(const [code,name,country] of [['SYNTH-SA','Synthetic Saudi Entity','SA'],['SYNTH-AE','Synthetic UAE Entity','AE']]){
      let item=all.find(e=>e.code===code&&e.organizationId===org.id);
      if(!item)item=await api<Entity>('/legal-entities','POST',{organizationId:org.id,code,name,country});
      const path=`/legal-entities/${item.id}`;
      const bs=await api<{items:Branch[]}>(path+'/branches?size=100');
      if(!bs.items.some(b=>b.code==='DEMO'))await api(path+'/branches','POST',{code:'DEMO',name:'Synthetic Demonstration Branch'});
      const cs=await api<{items:Customer[]}>(path+'/customers?size=100');
      if(!cs.items.some(c=>c.externalCode==='DEMO-CUSTOMER'))await api(path+'/customers','POST',{externalCode:'DEMO-CUSTOMER',name:'Synthetic Test Customer'});
    }
    await load();
    // Reload scoped data even if the selected entity did not change.
    const selected=entity||(await api<Entity[]>('/legal-entities'))[0]?.id;
    if(selected){setBranches((await api<{items:Branch[]}>(`/legal-entities/${selected}/branches?size=100`)).items);setCustomers((await api<{items:Customer[]}>(`/legal-entities/${selected}/customers?size=100`)).items);}
  }
  async function createInvoice(){if(!entity||!branches[0]||!customers[0])throw new Error('Prepare synthetic test data first.');const created=await api<Invoice>(`/legal-entities/${entity}/invoices`,'POST',{branchId:branches[0].id,customerId:customers[0].id,sourceSystem:'DASHBOARD',sourceNumber,currency:'SAR',lines:[{description:'Synthetic demonstration item',quantity:quantity,unitCode:'EA',unitPrice:unitPrice,discount:0,taxCategory:'S',taxRate:taxRate}]},{'Idempotency-Key':`${entity}:${sourceNumber}`});setInvoices(current=>[created,...current.filter(i=>i.id!==created.id)]);}
  return <div className="workbench"><header><a href="/">L’AZURDE <small>E-INVOICING</small></a><span>LOCAL DEVELOPMENT · NO REGULATORY SUBMISSIONS</span>{me&&<button onClick={()=>void action(signOut)}>Sign out</button>}</header>
    <main><div className="work-heading"><div><p className="eyebrow">SYNTHETIC TEST WORKSPACE</p><h1>Core data workspace</h1><p>Sign in, prepare your entities, and verify access to development data.</p></div><span className="env-badge">PHASE 2</span></div>
    {error&&<div role="alert" className="work-error">{error}</div>}
    {!ready?<p role="status">Loading identity session…</p>:!me?<section className="work-card"><h2>Start your test session</h2><p>Use the local development account. Credentials are stored only in your local .env file.</p><button className="primary" disabled={busy} onClick={()=>void action(signIn)}>Sign in with local identity provider</button>{identity.authenticated&&<button onClick={()=>void action(load)}>Retry access check</button>}</section>:<>
    <section className="work-toolbar"><div><b>{me.displayName}</b><small>{me.platformAdmin?'Platform administrator':'Entity-scoped access'}</small></div><label>Legal entity<select value={entity} onChange={e=>setEntity(e.target.value)}><option value="">Select an entity</option>{entities.map(e=><option key={e.id} value={e.id}>{e.name} · {e.country}</option>)}</select></label>{me.platformAdmin&&<button disabled={busy} onClick={()=>void action(seed)}>Prepare synthetic test data</button>}</section>
    <div className="work-columns"><section className="work-card"><h2>Branches</h2>{branches.length?branches.map(b=><p key={b.id}>{b.code} — {b.name}</p>):<p>No branches in the selected entity.</p>}</section><section className="work-card"><h2>Customers</h2>{customers.length?customers.map(c=><p key={c.id}>{c.externalCode} — {c.name}</p>):<p>No customers in the selected entity.</p>}</section></div>
    <section className="work-card"><div className="work-row"><div><h2>Create synthetic invoice</h2><p>Totals are calculated by the server. Regulatory submission is disabled.</p></div><span className="work-badge">NOT VALIDATED</span></div><div className="work-form"><label>Source number<input value={sourceNumber} onChange={e=>setSourceNumber(e.target.value)} /></label><label>Quantity<input type="number" min="0.000001" step="0.01" value={quantity} onChange={e=>setQuantity(e.target.value)} /></label><label>Unit price (SAR)<input type="number" min="0" step="0.01" value={unitPrice} onChange={e=>setUnitPrice(e.target.value)} /></label><label>Tax rate<input type="number" min="0" max="100" step="0.01" value={taxRate} onChange={e=>setTaxRate(e.target.value)} /></label><button className="primary full" disabled={busy||!branches.length||!customers.length} onClick={()=>void action(createInvoice)}>Create invoice</button></div></section>
    <section className="work-card"><div className="work-row"><h2>Invoices</h2><span className="work-badge">{invoices.length} saved</span></div>{invoices.length?<div className="table-scroll"><table><thead><tr><th>Source</th><th>Subtotal</th><th>Tax</th><th>Total</th><th>Status</th></tr></thead><tbody>{invoices.map(i=><tr key={i.id}><td>{i.sourceNumber}</td><td>{i.subtotal.toFixed(2)} {i.currency}</td><td>{i.taxTotal.toFixed(2)}</td><td><b>{i.grandTotal.toFixed(2)}</b></td><td><span className="work-badge">{i.regulatoryStatus}</span></td></tr>)}</tbody></table></div>:<p>No invoices yet. Create one above.</p>}</section>
    </>}
    <footer>Development data only. No official SDK validation or tax authority connection.</footer></main></div>;
}
