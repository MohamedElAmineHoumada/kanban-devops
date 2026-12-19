import { useCallback, useEffect, useState } from 'react';
import { api } from './api';

function Inline({ placeholder, label, onAdd }) {
  const [value, setValue] = useState('');
  const submit = (e) => {
    e.preventDefault();
    if (value.trim()) {
      onAdd(value.trim());
      setValue('');
    }
  };
  return (
    <form className="inline" onSubmit={submit}>
      <input value={value} onChange={(e) => setValue(e.target.value)} placeholder={placeholder} aria-label={placeholder} />
      <button type="submit">{label}</button>
    </form>
  );
}

export default function App() {
  const [info, setInfo] = useState(null);
  const [online, setOnline] = useState(true);
  const [boards, setBoards] = useState([]);
  const [boardId, setBoardId] = useState(null);
  const [board, setBoard] = useState(null);
  const [history, setHistory] = useState([]);
  const [showHistory, setShowHistory] = useState(false);
  const [error, setError] = useState('');
  const [dragId, setDragId] = useState(null);
  const [overCol, setOverCol] = useState(null);
  const [query, setQuery] = useState('');

  // Interroge /api/version toutes les 2 s : la couleur du bandeau change quand la version bascule.
  useEffect(() => {
    let stopped = false;
    const tick = async () => {
      try {
        const v = await api.version();
        if (!stopped) { setInfo(v); setOnline(true); }
      } catch {
        if (!stopped) setOnline(false);
      }
    };
    tick();
    const timer = setInterval(tick, 2000);
    return () => { stopped = true; clearInterval(timer); };
  }, []);

  const major = info?.version?.split('.')[0] ?? '1';
  useEffect(() => { document.documentElement.dataset.v = major; }, [major]);

  const refresh = useCallback(async (id) => {
    const list = await api.boards();
    setBoards(list);
    const current = id === undefined ? boardId : id;
    const target = list.some((b) => b.id === current) ? current : list[0]?.id ?? null;
    setBoardId(target);
    setBoard(target ? await api.board(target) : null);
    setHistory(await api.history());
  }, [boardId]);

  const guard = async (fn) => {
    try {
      await fn();
      setError('');
    } catch {
      setError('Action impossible : l’API ne répond pas ou a refusé la requête.');
    }
  };

  useEffect(() => { guard(() => refresh()); /* chargement initial */ }, []); // eslint-disable-line

  const drop = (colId, index) => guard(async () => {
    if (!dragId) return;
    const fromCol = board.columns.find((c) => c.cards.some((k) => k.id === dragId));
    let position = index;
    if (fromCol.id === colId && fromCol.cards.findIndex((k) => k.id === dragId) < index) position = index - 1;
    setDragId(null);
    setOverCol(null);
    await api.move(dragId, colId, position);
    await refresh();
  });

  return (
    <div className="app">
      <header className="band">
        <h1>Kanban</h1>
        <div className="status" role="status">
          {online ? (
            <>
              <span className="pill">version {info?.version ?? '…'}</span>
              <span className="host">{info?.host}</span>
            </>
          ) : (
            <span className="pill down">API injoignable</span>
          )}
        </div>
      </header>

      <main>
        <div className="toolbar">
          <select value={boardId ?? ''} onChange={(e) => guard(() => refresh(Number(e.target.value)))} aria-label="Tableau">
            {boards.length === 0 && <option value="">Aucun tableau</option>}
            {boards.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
          </select>
          <Inline placeholder="Nouveau tableau" label="Créer" onAdd={(n) => guard(async () => { const b = await api.createBoard(n); await refresh(b.id); })} />
          {board && <button className="ghost" onClick={() => guard(async () => { await api.deleteBoard(board.id); await refresh(null); })}>Supprimer ce tableau</button>}
          <input className="search" type="search" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Rechercher une carte" aria-label="Rechercher une carte" />
          <span className="spacer" />
          <a className="btn" href="/api/export?format=csv">Exporter en CSV</a>
          <a className="btn" href="/api/export?format=json">Exporter en JSON</a>
          <button onClick={() => setShowHistory((s) => !s)}>{showHistory ? 'Masquer l’historique' : 'Historique'}</button>
        </div>

        {error && <p className="error" role="alert">{error}</p>}

        {!board ? (
          <p className="empty">Créez votre premier tableau pour commencer.</p>
        ) : (
          <div className="layout">
            <div className="columns">
              {board.columns.map((col) => (
                <section
                  key={col.id}
                  className={'column' + (overCol === col.id ? ' over' : '')}
                  onDragOver={(e) => { e.preventDefault(); setOverCol(col.id); }}
                  onDragLeave={() => setOverCol(null)}
                  onDrop={() => drop(col.id, col.cards.length)}
                >
                  <div className="column-head">
                    <h2>{col.name} <small>{col.cards.length}</small></h2>
                    <button className="x" title="Supprimer la colonne" onClick={() => guard(async () => { await api.deleteColumn(col.id); await refresh(); })}>×</button>
                  </div>
                  {col.cards.map((card, i) => (
                    <article
                      key={card.id}
                      className={'card' + (dragId === card.id ? ' dragging' : '') + (query && !card.title.toLowerCase().includes(query.toLowerCase()) ? ' dim' : '')}
                      draggable
                      onDragStart={() => setDragId(card.id)}
                      onDragEnd={() => { setDragId(null); setOverCol(null); }}
                      onDrop={(e) => { e.stopPropagation(); drop(col.id, i); }}
                    >
                      <span>{card.title}</span>
                      <button className="x" title="Supprimer la carte" onClick={() => guard(async () => { await api.deleteCard(card.id); await refresh(); })}>×</button>
                    </article>
                  ))}
                  <Inline placeholder="Nouvelle carte" label="Ajouter" onAdd={(t) => guard(async () => { await api.addCard(col.id, t); await refresh(); })} />
                </section>
              ))}
              <section className="column new">
                <Inline placeholder="Nouvelle colonne" label="Ajouter" onAdd={(n) => guard(async () => { await api.addColumn(board.id, n); await refresh(); })} />
              </section>
            </div>

            {showHistory && (
              <aside className="history" aria-label="Historique des actions">
                <h2>Historique</h2>
                {history.length === 0 && <p className="empty">Aucune action pour le moment.</p>}
                <ul>
                  {history.map((h) => (
                    <li key={h.id}>
                      <time>{new Date(h.createdAt).toLocaleTimeString('fr-FR')}</time>
                      <span>{h.details}</span>
                    </li>
                  ))}
                </ul>
              </aside>
            )}
          </div>
        )}
      </main>
    </div>
  );
}
