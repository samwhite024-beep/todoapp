import { useCallback, useEffect, useRef, useState } from 'react';
import { Bridge, type LaunchRoute, type ListName, type Snapshot } from './bridge';

const LISTS: { key: ListName; label: string }[] = [
  { key: 'BACKLOG', label: 'Backlog' },
  { key: 'TODAY', label: 'Today' },
  { key: 'PRIORITY', label: 'Priority' },
];

export function App() {
  const [snap, setSnap] = useState<Snapshot | null>(null);
  const [tab, setTab] = useState<ListName>('PRIORITY');
  const [detailsId, setDetailsId] = useState<string | null>(null);
  const [draft, setDraft] = useState('');
  const [message, setMessage] = useState('');
  const [, setTick] = useState(0);
  const input = useRef<HTMLInputElement>(null);

  const refresh = useCallback(async () => setSnap(await Bridge.snapshot()), []);

  const applyRoute = useCallback((r: LaunchRoute) => {
    if (r.route === 'capture') {
      setTab('BACKLOG'); // Add ALWAYS captures into Backlog, whatever widget it came from.
      setDetailsId(null);
      setTimeout(() => input.current?.focus(), 50);
    } else if (r.route === 'details' && r.taskId) {
      setDetailsId(r.taskId);
    } else if (r.route === 'list' && r.list) {
      setTab(r.list);
      setDetailsId(null);
    }
  }, []);

  useEffect(() => {
    void refresh();
    void Bridge.getLaunchRoute().then(applyRoute);
    const handles = [
      Bridge.addListener('changed', () => void refresh()),
      Bridge.addListener('route', applyRoute),
    ];
    const onVisible = () => document.visibilityState === 'visible' && void refresh();
    document.addEventListener('visibilitychange', onVisible);
    const ticker = setInterval(() => setTick((n) => n + 1), 500); // only re-renders the Undo banner
    return () => {
      document.removeEventListener('visibilitychange', onVisible);
      clearInterval(ticker);
      handles.forEach((h) => void h.then((x) => x.remove()));
    };
  }, [refresh, applyRoute]);

  if (!snap) return <p>Loading…</p>;

  const active = snap.tasks.filter((t) => t.status === 'ACTIVE' && t.list === tab);
  const now = Date.now();
  const undos = snap.undo.filter((u) => u.deadlineMs > now);
  const details = snap.tasks.find((t) => t.id === detailsId) ?? null;

  const run = async (p: Promise<{ ok: boolean; outcome: string }>) => {
    const r = await p;
    setMessage(r.ok ? '' : `Refused: ${r.outcome}`);
    await refresh();
  };

  return (
    <main>
      <h1>FamilyToDo — Android architecture spike</h1>
      <div className="banner">TEST ONLY · synthetic data · not the application · no network, no account</div>

      <div className="tabs" role="tablist">
        {LISTS.map((l) => (
          <button key={l.key} role="tab" aria-selected={tab === l.key} onClick={() => setTab(l.key)}>
            {l.label} ({snap.tasks.filter((t) => t.status === 'ACTIVE' && t.list === l.key).length}
            {l.key === 'PRIORITY' ? '/5' : ''})
          </button>
        ))}
      </div>

      <form
        className="add"
        onSubmit={(e) => {
          e.preventDefault();
          const title = draft.trim();
          if (!title) return;
          void Bridge.addTask({ title }).then(() => {
            setDraft('');
            setTab('BACKLOG');
            return refresh();
          });
        }}
      >
        <input ref={input} value={draft} onChange={(e) => setDraft(e.target.value)} placeholder="Add task (goes to Backlog)" maxLength={200} />
        <button type="submit">Add</button>
      </form>

      {undos.map((u) => {
        const t = snap.tasks.find((x) => x.id === u.taskId);
        return (
          <div className="undo" key={u.taskId}>
            <span>Completed “{t?.title ?? u.taskId}”</span>
            <button onClick={() => void Bridge.undoComplete({ id: u.taskId, resultingVersion: u.resultingVersion }).then((r) => { setMessage(r.ok ? r.outcome : `Refused: ${r.outcome}`); return refresh(); })}>
              Undo
            </button>
          </div>
        );
      })}
      {message && <p role="status">{message}</p>}

      <ul style={{ listStyle: 'none', padding: 0 }}>
        {active.map((t) => (
          <li className="row" key={t.id}>
            <button className="circle" aria-label={`Complete ${t.title}`} onClick={() => void run(Bridge.completeTask({ id: t.id }))} />
            <button className="title" onClick={() => setDetailsId(t.id)}>{t.title}</button>
            {LISTS.filter((l) => l.key !== t.list).map((l) => (
              <button key={l.key} className="move" onClick={() => void run(Bridge.moveTask({ id: t.id, list: l.key }))}>
                → {l.label}
              </button>
            ))}
          </li>
        ))}
        {active.length === 0 && <li>Nothing here.</li>}
      </ul>

      {details && (
        <section className="panel" aria-label="Task details">
          <strong>Details (deep-link target)</strong>
          <div>{details.title}</div>
          <div>id {details.id}</div>
          <div>list {details.list} · {details.status} · v{details.version}</div>
          <button onClick={() => setDetailsId(null)}>Close</button>
        </section>
      )}

      <div className="meta">Pending outbox operations (native Room): {snap.outboxCount}</div>
      <details className="panel">
        <summary>Native event log (newest first)</summary>
        <ul style={{ listStyle: 'none', padding: 0, fontFamily: 'monospace', fontSize: '.7rem' }}>
          {snap.diag.map((d, i) => (
            <li key={i}>
              {new Date(d.ts).toISOString().slice(11, 23)} {d.kind} {d.detail}
            </li>
          ))}
        </ul>
      </details>
      <div className="tools">
        <button onClick={() => void Bridge.seedSynthetic().then(refresh)}>Seed synthetic tasks</button>
        <button onClick={() => void Bridge.resetAll().then(refresh)}>Reset all</button>
      </div>
    </main>
  );
}
