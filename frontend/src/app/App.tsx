import { useEffect, useRef, useState, type FormEvent } from 'react';
import { getModules, type ModuleDescriptor } from '../core/api/modules';

const views = [
  { id: 'overview', label: 'Overview', title: 'Digital overview', description: 'One workspace to analyze, understand and improve digital products.' },
  { id: 'visual', label: 'Visual', title: 'Visual intelligence', description: 'Explore captured interfaces and evidence-linked annotations.' },
  { id: 'seo', label: 'SEO', title: 'Search intelligence', description: 'Technical SEO, search visibility and optimization opportunities.' },
  { id: 'engineering', label: 'Engineering', title: 'Engineering quality', description: 'Evaluate technical health, API quality and development practices.' },
  { id: 'performance', label: 'Performance', title: 'Performance', description: 'Assess speed, accessibility and reliability.' },
  { id: 'growth', label: 'Growth', title: 'Growth intelligence', description: 'Explore product improvements and competitor insights.' },
  { id: 'reports', label: 'Reports', title: 'Reports', description: 'Consolidate evidence, findings and recommendations.' },
] as const;
type View = typeof views[number]['id'];
type Region = 'navigation' | 'action';

function VisualCapture() {
  const [region, setRegion] = useState<Region>('navigation');
  return <section className="section" aria-labelledby="capture-title">
    <div className="section-head"><div><div className="eyebrow">01 / CAPTURE</div><h2 id="capture-title">Screenshot analysis</h2></div><span className="pill">Illustrative capture · Demo</span></div>
    <div className="capture-grid">
      <div className="frame">
        <div className="browser-bar"><span className="dots" aria-hidden="true">● ● ●</span><span>example.test</span></div>
        <div className="capture" aria-label="Illustrative website capture">
          <button type="button" className={'region'+(region==='navigation'?' selected':'')} aria-pressed={region==='navigation'} onClick={()=>setRegion('navigation')}>
            <span className="number">01</span><strong>studio.</strong><span>Home &nbsp; Products &nbsp; About</span>
          </button>
          <div className="sample-hero"><div className="eyebrow">DESIGNED FOR BETTER WORK</div><h3>Make room for great ideas.</h3><p>A sample landing page for exploring visual annotations.</p>
            <button type="button" className={'region cta'+(region==='action'?' selected':'')} aria-pressed={region==='action'} onClick={()=>setRegion('action')}><span className="number">02</span>Explore products →</button>
          </div>
          <div className="sample-grid" aria-hidden="true"><div/><div/><div/></div>
        </div>
      </div>
      <aside className="notes" aria-label="Element annotations"><div className="eyebrow">CONTEXT / ANNOTATIONS</div><h2>Element insights</h2>
        <button type="button" className={'note'+(region==='navigation'?' selected':'')} aria-pressed={region==='navigation'} onClick={()=>setRegion('navigation')}><span className="number">01</span><span><strong>Primary navigation</strong><small>Connects visitors to the main sections. Inspect its hierarchy and accessibility.</small></span></button>
        <button type="button" className={'note'+(region==='action'?' selected':'')} aria-pressed={region==='action'} onClick={()=>setRegion('action')}><span className="number">02</span><span><strong>Primary action</strong><small>Directs visitors toward the next step. Review its clarity and prominence.</small></span></button>
        <p className="muted">Select an element or note to focus the matching region. This example is not a measured result.</p>
      </aside>
    </div>
  </section>;
}

export function App() {
  const [active,setActive] = useState<View>('overview');
  const [modules,setModules] = useState<ModuleDescriptor[]>([]);
  const [state,setState] = useState<'loading'|'ready'|'error'>('loading');
  const [attempt,setAttempt] = useState(0);
  const [query,setQuery] = useState('');
  const [feedback,setFeedback] = useState('');
  const shell=useRef<HTMLDivElement>(null);
  const dock=useRef<HTMLElement>(null);
  const nav=useRef<HTMLElement>(null);
  const scroll=useRef<HTMLDivElement>(null);
  const view=views.find(m=>m.id===active)!;

  useEffect(()=>{
    const controller=new AbortController();
    setState('loading');
    getModules(controller.signal).then(data=>{
      if(!controller.signal.aborted){setModules(data);setState('ready');}
    }).catch(()=>{
      if(!controller.signal.aborted){setModules([]);setState('error');}
    });
    return ()=>controller.abort();
  },[attempt]);
  useEffect(()=>{
    const element=dock.current;
    if(!element)return;
    const sync=()=>shell.current?.style.setProperty('--dock-height',Math.ceil(element.getBoundingClientRect().height)+'px');
    sync();
    const observer=typeof ResizeObserver==='function'?new ResizeObserver(sync):undefined;
    observer?.observe(element);
    window.addEventListener('resize',sync);
    return ()=>{observer?.disconnect();window.removeEventListener('resize',sync);};
  },[feedback]);
  function navigate(id:View){
    setActive(id);setFeedback('');
    scroll.current?.scrollTo({top:0,behavior:'auto'});
    nav.current?.querySelector<HTMLButtonElement>('[data-view="'+id+'"]')?.focus({preventScroll:true});
  }
  function submit(event:FormEvent<HTMLFormElement>){
    event.preventDefault();
    setFeedback(query.trim()?'Analysis is not connected yet. No request was sent.':'Enter a URL or analysis request.');
  }
  return <div className="app-shell" ref={shell}>
    <div className="scroll-area" role="region" aria-label="Scrollable workspace" tabIndex={0} ref={scroll}>
      <header className="top"><a href="/" className="brand" aria-label="Nexoridge home" onClick={event=>{event.preventDefault();navigate('overview');}}><img src="/assets/brand/mark.svg" width="36" height="36" alt=""/><span className="wordmark">nexoridge<span className="brand-dot">.</span></span></a><span className="muted brand-descriptor">Digital intelligence workspace · DevAtlas</span><span className="pill" role="status">{state==='ready'?'Registry connected':state==='loading'?'Connecting…':'Registry unavailable'}</span></header>
      <main className="workspace" id="workspace">
        <div className="eyebrow">WORKSPACE / {view.label.toUpperCase()}</div>
        <h1>{view.title}</h1><p className="lede">{view.description}</p>
        {active==='overview'?<>
          <section aria-label="Workspace views"><div className="module-grid">{views.filter(m=>m.id!=='overview').map(m=><button key={m.id} type="button" className="module-card" onClick={()=>navigate(m.id)}><strong>{m.label}</strong><p>{m.description}</p><small>{m.id==='visual'?'Interactive demo':'Planned view'}</small></button>)}</div></section>
          <section className="section registry" aria-labelledby="registry-heading"><div className="section-head"><div><div className="eyebrow">PLATFORM / LIVE REGISTRY</div><h2 id="registry-heading">Console modules</h2></div><span className="pill">Read only</span></div>
            {state==='loading'&&<p role="status">Loading module registry…</p>}
            {state==='error'&&<div role="alert"><p>Unable to reach the platform API.</p><button type="button" className="retry" onClick={()=>setAttempt(n=>n+1)}>Retry</button></div>}
            {state==='ready'&&(modules.length===0?<p>No modules registered.</p>:<ul className="registry-list">{modules.map(m=><li key={m.id}><h3>{m.name}</h3><p>{m.description}</p><span className="pill">{m.availability==='PLANNED'?'Planned':'Available in registry'}</span></li>)}</ul>)}
            <p className="muted">Registry availability does not enable execution. Capture, AI analysis and persistence are not connected in this build.</p>
          </section>
        </>:active==='visual'?<VisualCapture/>:<section className="section"><h2>Module foundation</h2><p className="muted">Reserved for future implementation. No live analysis is available for this view.</p></section>}
      </main>
    </div>
    <div className="bottom-fade-mask" aria-hidden="true"/>
    <aside className="dock" aria-label="Workspace controls" ref={dock}>
      <nav aria-label="Modules" ref={nav}>{views.map(m=><button key={m.id} data-view={m.id} type="button" aria-current={active===m.id?'page':undefined} onClick={()=>navigate(m.id)}>{m.label}</button>)}</nav>
      <form onSubmit={submit}><label className="sr-only" htmlFor="query">Analysis request</label><input id="query" placeholder="Enter a URL or ask about a project…" autoComplete="off" value={query} onChange={e=>setQuery(e.target.value)}/><button type="submit" className="run">Analyze <span aria-hidden="true">↑</span></button></form>
      <p role="status">{feedback}</p>
    </aside>
  </div>;
}
