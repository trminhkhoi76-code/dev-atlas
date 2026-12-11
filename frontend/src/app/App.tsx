import { useEffect, useRef, useState, type FormEvent } from 'react';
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
    <header><h1>DevAtlas</h1><p>Engineering tools in one workspace.</p></header>
    {modules.some(module => module.id === 'capture' && module.availability === 'AVAILABLE') && <CaptureForm />}
    <section aria-labelledby="modules-heading">
      <h2 id="modules-heading">Modules</h2>
      {state === 'loading' && <p role="status">Loading module registry…</p>}
      {state === 'error' && <div role="alert"><p>Unable to reach the platform API.</p><button onClick={() => setAttempt(n => n + 1)}>Retry</button></div>}
      {state === 'ready' && (modules.length === 0 ? <p>No modules registered.</p> : <ul className="modules">
        {modules.map(module => <li key={module.id}><h3>{module.name}</h3><p>{module.description}</p><small>{module.availability === 'PLANNED' ? 'Planned' : 'Available'}</small></li>)}
      </ul>)}
    </section>
  </main>;
}

function CaptureForm() {
  const [url, setUrl] = useState('');
  const [image, setImage] = useState('');
  const [status, setStatus] = useState('');
  const [running, setRunning] = useState(false);
  const currentRequest = useRef<AbortController | null>(null);
  const imageUrl = useRef('');

  useEffect(() => () => {
    currentRequest.current?.abort();
    URL.revokeObjectURL(imageUrl.current);
  }, []);

  async function capture(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    currentRequest.current?.abort();
    const controller = new AbortController();
    currentRequest.current = controller;
    const { signal } = controller;
    URL.revokeObjectURL(imageUrl.current);
    imageUrl.current = '';
    setImage('');
    setRunning(true);
    setStatus('Capturing website…');
    try {
      const value = url.trim();
      let website: URL;
      try {
        website = new URL(/^[a-z][a-z0-9+.-]*:\/\//i.test(value) ? value : 'https://' + value);
        if (!['http:', 'https:'].includes(website.protocol) || website.username || website.password) throw new Error();
      } catch {
        throw new Error('Enter a public website URL.');
      }
      const response = await fetch('/api/v1/captures', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ url: website.href }),
        signal,
      });
      if (response.status === 400) throw new Error('Enter a public website URL.');
      if (response.status !== 202) throw new Error('Could not submit the screenshot job.');
      const { jobId } = await response.json() as { jobId: string };
      const imagePath = '/api/v1/captures/' + encodeURIComponent(jobId) + '/image';
      const deadline = Date.now() + 120_000;
      while (Date.now() < deadline && !signal.aborted) {
        const result = await fetch(imagePath, { method: 'GET', cache: 'no-store', signal });
        if (result.status === 200) {
          const png = await result.blob();
          if (signal.aborted) return;
          imageUrl.current = URL.createObjectURL(png);
          setImage(imageUrl.current);
          setStatus(result.headers.get('X-Capture-Video-Status') === 'timeout'
            ? 'Screenshot ready. A video frame did not load before the time limit.'
            : 'Screenshot ready.');
          return;
        }
        if (result.status === 422) throw new Error('This page could not be captured. Check the URL or try another public website.');
        if (result.status !== 204) throw new Error('Could not retrieve the screenshot.');
        await new Promise(resolve => setTimeout(resolve, 3500));
      }
      if (!signal.aborted) setStatus('The screenshot did not arrive within two minutes.');
    } catch (error) {
      if (!signal.aborted) setStatus(error instanceof Error ? error.message : 'Capture failed.');
    } finally {
      if (!signal.aborted) setRunning(false);
    }
  }

  return <section aria-labelledby="capture-heading">
    <h2 id="capture-heading">Website Capture</h2>
    <form onSubmit={capture}>
      <label htmlFor="capture-url">Website URL</label>
      <div className="capture-controls">
        <input id="capture-url" type="text" inputMode="url" autoComplete="url" required maxLength={2048}
          placeholder="https://www.example.org" value={url} onChange={event => setUrl(event.target.value)} />
        <button disabled={running} type="submit">Capture screenshot</button>
      </div>
    </form>
    {status && <p role="status">{status}</p>}
    {image && <>
      <img className="capture-image" src={image} alt="Captured website viewport" />
      <a href={image} download="screenshot.png">Download PNG</a>
    </>}
  </section>;
}
