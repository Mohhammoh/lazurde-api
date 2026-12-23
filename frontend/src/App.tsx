import { useEffect, useState } from 'react';

type Status = { environment: string; regulatoryStatus: string; submissionsEnabled: boolean };
const copy = {
  en: { overview: 'Platform overview', subtitle: 'One workspace. Every entity. A clear path to compliance.', eyebrow: 'GROUP FINANCE / E-INVOICING', foundation: 'Development foundation', notice: 'Synthetic planning data · Regulatory submissions disabled', target: 'Annual transaction target', entities: 'Legal entities in scope', markets: 'Markets connected', connected: '0 of 2 · integration pending', landscape: 'Your integration landscape', country: 'Market', entity: 'Entities', volume: 'Annual volume', state: 'Readiness', pending: 'Not connected', ksa: 'Saudi Arabia', uae: 'United Arab Emirates', roadmap: 'Building with confidence', step1: 'Architecture & foundation', step2: 'Identity & core data', step3: 'Invoice processing', step4: 'Official SDK validation', planned: 'Planned', current: 'In development', service: 'Platform service', checking: 'Checking backend…', online: 'Backend connected', offline: 'Backend unavailable', retry: 'Retry connection', gate: 'Compliance gate', gateText: 'No invoices have been validated by the official ZATCA SDK or submitted to a tax authority.', scope: 'Initial scope', scopeText: 'KSA direct integration and UAE integration through an accredited service provider.', footer: 'L’azurde Group · Enterprise E-Invoicing', locale: 'العربية', theme: 'Change theme' },
  ar: { overview: 'نظرة عامة على المنصة', subtitle: 'مساحة عمل واحدة لكل الكيانات ومسار واضح للامتثال.', eyebrow: 'مالية المجموعة / الفوترة الإلكترونية', foundation: 'بيئة التطوير الأساسية', notice: 'بيانات تخطيط تجريبية · الإرسال للجهات الضريبية معطل', target: 'المعاملات السنوية المستهدفة', entities: 'الكيانات القانونية ضمن النطاق', markets: 'الأسواق المتصلة', connected: '٠ من ٢ · التكامل قيد الانتظار', landscape: 'نظرة على التكامل', country: 'السوق', entity: 'الكيانات', volume: 'الحجم السنوي', state: 'الجاهزية', pending: 'غير متصل', ksa: 'المملكة العربية السعودية', uae: 'الإمارات العربية المتحدة', roadmap: 'نبني بثقة', step1: 'البنية والأساس', step2: 'الهوية والبيانات الأساسية', step3: 'معالجة الفواتير', step4: 'التحقق بالحزمة الرسمية', planned: 'مخطط', current: 'قيد التطوير', service: 'خدمة المنصة', checking: 'جارٍ التحقق…', online: 'الخادم متصل', offline: 'الخادم غير متاح', retry: 'إعادة المحاولة', gate: 'بوابة الامتثال', gateText: 'لم يتم التحقق من أي فاتورة بالحزمة الرسمية أو إرسالها إلى جهة ضريبية.', scope: 'النطاق الأولي', scopeText: 'تكامل مباشر في السعودية وتكامل عبر مزود خدمة معتمد في الإمارات.', footer: 'مجموعة لازوردي · الفوترة الإلكترونية', locale: 'English', theme: 'تغيير المظهر' },
};
export default function App() {
  const [lang, setLang] = useState<'en'|'ar'>('en');
  const [dark, setDark] = useState(false);
  const [status, setStatus] = useState<Status | null>(null);
  const [connection, setConnection] = useState<'checking'|'online'|'offline'>('checking');
  const [attempt, setAttempt] = useState(0);
  const t = copy[lang];
  useEffect(() => { document.documentElement.lang = lang; document.documentElement.dir = lang === 'ar' ? 'rtl' : 'ltr'; }, [lang]);
  useEffect(() => {
    const controller = new AbortController();
    setConnection('checking');
    const timeout = setTimeout(() => controller.abort(), 5000);
    fetch('/api/v1/platform/status', { signal: controller.signal })
      .then(r => { if (!r.ok) throw new Error('Unavailable'); return r.json(); })
      .then((data: Status) => { if (data.regulatoryStatus !== 'NOT_VALIDATED' || data.submissionsEnabled !== false) throw new Error('Unexpected capabilities'); setStatus(data); setConnection('online'); })
      .catch(() => { setStatus(null); setConnection('offline'); })
      .finally(() => clearTimeout(timeout));
    return () => { controller.abort(); clearTimeout(timeout); };
  }, [attempt]);
  return <div className={dark ? 'app dark' : 'app'}>
    <aside className="sidebar"><div className="brand">L’AZURDE<span>E-INVOICING PLATFORM</span></div><div className="workspace-label">{t.foundation}</div><div className="nav-active"><span>▦</span> {t.overview}</div><div className="sidebar-bottom"><span className="diamond">◇</span><p>{t.footer}</p><small>v0.1 · DEVELOPMENT</small></div></aside>
    <main><header><span className="breadcrumb">{t.eyebrow}</span><div className="actions"><a href="/dashboard">Dashboard ↗</a><a href="/workspace">Test workspace ↗</a><button onClick={() => setLang(lang === 'en' ? 'ar' : 'en')}>{t.locale}</button><button aria-label={t.theme} onClick={() => setDark(!dark)}>{dark ? '☀' : '☾'}</button><span className="avatar">L</span></div></header>
    <section className="heading"><div><p className="eyebrow">{t.foundation}</p><h1>{t.overview}</h1><p>{t.subtitle}</p></div><span className="env-badge">DEVELOPMENT</span></section>
    <div className="notice"><span>◇</span>{t.notice}</div>
    <section className="metrics"><article><span>{t.target}</span><strong>121,500</strong><small>KSA 120,000 · UAE 1,500</small></article><article><span>{t.entities}</span><strong>03</strong><small>KSA 2 · UAE 1</small></article><article><span>{t.markets}</span><strong>00</strong><small>{t.connected}</small></article></section>
    <div className="grid"><section className="panel landscape"><div className="panel-title"><h2>{t.landscape}</h2><span>SA · AE</span></div><div className="table-wrap"><table><thead><tr><th>{t.country}</th><th>{t.entity}</th><th>{t.volume}</th><th>{t.state}</th></tr></thead><tbody>{[[t.ksa,'SA','2','120,000'],[t.uae,'AE','1','1,500']].map(([name,code,n,total])=><tr key={code}><td><span className="country-code">{code}</span><b>{name}</b></td><td>{n}</td><td>{total}</td><td><span className="badge">{t.pending}</span></td></tr>)}</tbody></table></div><div className="scope"><span>↗</span><div><b>{t.scope}</b><p>{t.scopeText}</p></div></div></section>
    <section className="panel roadmap"><h2>{t.roadmap}</h2>{[t.step1,t.step2,t.step3,t.step4].map((s,i)=><div className="step" key={s}><span className={i===0?'step-number active':'step-number'}>{String(i+1).padStart(2,'0')}</span><div><b>{s}</b><small>{i===0?t.current:t.planned}</small></div></div>)}</section>
    <section className="panel service"><div><span className={'dot '+connection}></span><h2>{t.service}</h2></div><p role="status">{t[connection]}</p><small>{status?.environment ?? '—'}</small>{connection==='offline'&&<button onClick={()=>setAttempt(attempt+1)}>{t.retry}</button>}</section>
    <section className="panel gate"><span className="gate-icon">◇</span><div><h2>{t.gate}</h2><p>{t.gateText}</p></div></section></div>
    <footer>{t.footer}<span>NOT VALIDATED</span></footer></main></div>;
}
