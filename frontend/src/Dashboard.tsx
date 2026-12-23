import {useEffect,useState,type FormEvent} from 'react';
import {api,initializeIdentity,signIn,signOut} from './auth';
import {translations} from './dashboardText';
import {Overview,Invoices,MasterData,Access,Audit,Integrations,Notifications,Settings,useData} from './DashboardPanels';
import type {Entity} from './Workspace';
import './dashboard.css';

type Me={displayName:string;platformAdmin:boolean;entities:Entity[]};
type Pref={language:'en'|'ar';theme:'light'|'dark';timezone:string};
const tabs=['overview','invoices','entities','access','integrations','audit','notifications','settings'] as const;
type Tab=typeof tabs[number];
export default function Dashboard(){
  const [me,setMe]=useState<Me|null>(null),[ready,setReady]=useState(false),[error,setError]=useState('');
  const [entityId,setEntityId]=useState(''),[tab,setTab]=useState<Tab>('overview');
  const [lang,setLang]=useState<'en'|'ar'>('en'),[theme,setTheme]=useState<'light'|'dark'>('light');
  const t=translations[lang],entity=me?.entities.find(e=>e.id===entityId);
  const preferences=useData<Pref>(entity?'/legal-entities/'+entity.id+'/dashboard/preferences':null);
  useEffect(()=>{if(preferences.data){setLang(preferences.data.language);setTheme(preferences.data.theme);}},[preferences.data]);
  useEffect(()=>{document.documentElement.lang=lang;document.documentElement.dir=lang==='ar'?'rtl':'ltr';},[lang]);
  async function load(){const user=await api<Me>('/me');setMe(user);setEntityId(current=>user.entities.some(e=>e.id===current)?current:user.entities[0]?.id||'');}
  useEffect(()=>{let active=true;initializeIdentity().then(async signedIn=>{if(signedIn&&active)await load();})
    .catch(()=>{if(active)setError('Local identity provider unavailable.');}).finally(()=>{if(active)setReady(true);});
    return()=>{active=false;};},[]);
  async function action(fn:()=>Promise<unknown>){setError('');try{await fn();}catch(e){setError(e instanceof Error?e.message:t.error);}}
  return <div className={'enterprise '+theme}>
    <aside className="ent-sidebar"><a className="ent-brand" href="/" aria-label="L’azurde E-Invoicing"><img src="/brand/lazurde-logo.png" alt="L’azurde"/><small>E-INVOICING</small></a>
      <div className="ent-caption">{t.development}</div>
      {me&&<nav aria-label={t.dashboard}>{tabs.map((key,i)=><button key={key} aria-current={tab===key?'page':undefined}
        className={tab===key?'selected':''} onClick={()=>setTab(key)}><span aria-hidden="true">{['▦','▤','◇','♙','⇄','≡','◉','⚙'][i]}</span>{t[key]}</button>)}</nav>}
      <div className="ent-side-foot">L’azurde Group · v0.1</div>
    </aside>
    <main className="ent-main"><header className="ent-header"><span>{t.dashboard}</span><div>
      <button onClick={()=>setLang(lang==='en'?'ar':'en')}>{t.language}</button>
      <button aria-label={t.theme} onClick={()=>setTheme(theme==='light'?'dark':'light')}>{theme==='light'?'☾':'☀'}</button>
      {me&&<button onClick={()=>void action(signOut)}>{t.signOut}</button>}</div></header>
      <div className="ent-content">
        <div className="ent-heading"><div><p className="ent-eyebrow">L’AZURDE / {t.development}</p>
          <h1>{me?t[tab]:t.dashboard}</h1></div><span className="dash-tag">{t.local}</span></div>
        <div className="ent-notice">{t.synthetic}</div>
        {error&&<p role="alert" className="dash-error">{error}</p>}
        {!ready?<p role="status">{t.loading}</p>:!me?<section className="dash-card"><p>{t.login}</p>
          <button className="dash-primary" onClick={()=>void action(signIn)}>{t.signIn}</button></section>:<>
          <div className="ent-toolbar"><div><b>{me.displayName}</b><small>{t.scope}</small></div>
            <label className="dash-field"><span>{t.entity}</span><select value={entityId} onChange={e=>setEntityId(e.target.value)}>
              {!me.entities.length&&<option value="">{t.noEntity}</option>}
              {me.entities.map(e=><option key={e.id} value={e.id}>{e.name} · {e.country}</option>)}</select></label></div>
          {tab==='entities'&&me.platformAdmin&&<CreateEntity t={t} onCreated={load}/>}
          {!entity?<p>{t.noEntity}</p>:<div key={entity.id} className="ent-panels">
            {tab==='overview'&&<Overview entity={entity} t={t}/>}
            {tab==='invoices'&&<Invoices entity={entity} t={t}/>}
            {tab==='entities'&&<MasterData entity={entity} t={t} admin={me.platformAdmin}/>}
            {tab==='access'&&<Access entity={entity} t={t}/>}
            {tab==='integrations'&&<Integrations entity={entity} t={t}/>}
            {tab==='audit'&&<Audit entity={entity} t={t}/>}
            {tab==='notifications'&&<Notifications entity={entity} t={t}/>}
            {tab==='settings'&&<Settings entity={entity} t={t} onPreferences={p=>{setLang(p.language);setTheme(p.theme);}}/>}
          </div>}
        </>}
        <footer className="ent-footer">L’azurde Group · NOT VALIDATED <a href="/workspace">{t.workspace}</a></footer>
      </div>
    </main>
  </div>;
}
function CreateEntity({t,onCreated}:{t:typeof translations.en;onCreated:()=>Promise<void>}){
  const [open,setOpen]=useState(false),[failure,setFailure]=useState(''),[revision,setRevision]=useState(0),[orgOpen,setOrgOpen]=useState(false);
  const {data:orgs,error}=useData<{id:string;name:string}[]>('/organizations',revision);
  function submit(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const f=new FormData(e.currentTarget);setFailure('');
    api('/legal-entities','POST',{organizationId:f.get('organization'),code:f.get('code'),name:f.get('name'),country:f.get('country'),taxIdentifier:f.get('taxId')||null})
      .then(async()=>{await onCreated();setOpen(false);}).catch(e=>setFailure(e.message));
  }
  function createOrg(e:FormEvent<HTMLFormElement>){
    e.preventDefault();const f=new FormData(e.currentTarget);setFailure('');
    api('/organizations','POST',{code:f.get('code'),name:f.get('name')}).then(()=>{setRevision(r=>r+1);setOrgOpen(false);})
      .catch(e=>setFailure(e.message));
  }
  return <section className="dash-card"><div className="dash-row"><button onClick={()=>setOpen(!open)}>{open?t.cancel:t.newEntity}</button>
    <button onClick={()=>setOrgOpen(!orgOpen)}>{orgOpen?t.cancel:t.organization}</button></div>
    {(error||failure)&&<p role="alert" className="dash-error">{error||failure}</p>}
    {orgOpen&&<form className="dash-form" onSubmit={createOrg}>
      <label className="dash-field">{t.code}<input name="code" required pattern="[A-Z0-9_-]{1,40}"/></label>
      <label className="dash-field">{t.name}<input name="name" required maxLength={200}/></label>
      <button className="dash-primary">{t.save}</button></form>}
    {open&&<form className="dash-form" onSubmit={submit}>
      <label className="dash-field">{t.organization}<select name="organization" required><option value="">{t.organization}</option>{orgs?.map(o=><option key={o.id} value={o.id}>{o.name}</option>)}</select></label>
      <label className="dash-field">{t.code}<input name="code" required pattern="[A-Z0-9_-]{1,40}"/></label>
      <label className="dash-field">{t.name}<input name="name" required maxLength={200}/></label>
      <label className="dash-field">{t.country}<select name="country"><option>SA</option><option>AE</option></select></label>
      <label className="dash-field">{t.taxId}<input name="taxId" maxLength={40}/></label>
      <button className="dash-primary">{t.save}</button></form>}</section>;
}
