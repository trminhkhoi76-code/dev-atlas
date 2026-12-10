import { useEffect, useState } from 'react';
import { getModules, type ModuleDescriptor } from '../core/api/modules';

export function App() {
  const [modules, setModules] = useState<ModuleDescriptor[]>([]);
  const [state, setState] = useState<'loading' | 'ready' | 'error'>('loading');
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    setState('loading');
    getModules(controller.signal).then(data => {
      if (!controller.signal.aborted) { setModules(data); setState('ready'); }
    }).catch(() => { if (!controller.signal.aborted) setState('error'); });
    return () => controller.abort();
  }, [attempt]);

  return <main className="workspace">
    <header><p className="eyebrow">Platform foundation</p><h1>DevAtlas</h1><p>Engineering tools in one workspace.</p></header>
    <section aria-labelledby="modules-heading">
      <h2 id="modules-heading">Modules</h2>
      {state === 'loading' && <p role="status">Loading module registry…</p>}
      {state === 'error' && <div role="alert"><p>Unable to reach the platform API.</p><button onClick={() => setAttempt(n => n + 1)}>Retry</button></div>}
      {state === 'ready' && (modules.length === 0 ? <p>No modules registered.</p> : <ul className="modules">
        {modules.map(module => <li key={module.id}><h3>{module.name}</h3><p>{module.description}</p><small>{module.availability === 'PLANNED' ? 'Planned' : 'Available'}</small></li>)}
      </ul>)}
    </section>
    <footer>Local foundation build · Visual design pending · No live integrations.</footer>
  </main>;
}
