async function call(url, options = {}) {
  const res = await fetch(url, { headers: { 'Content-Type': 'application/json' }, ...options });
  if (!res.ok) throw new Error(String(res.status));
  if (res.status === 204) return null;
  return res.json();
}
const body = (data) => JSON.stringify(data);

export const api = {
  version: () => call('/api/version'),
  boards: () => call('/api/boards'),
  board: (id) => call(`/api/boards/${id}`),
  createBoard: (name) => call('/api/boards', { method: 'POST', body: body({ name }) }),
  deleteBoard: (id) => call(`/api/boards/${id}`, { method: 'DELETE' }),
  addColumn: (boardId, name) => call(`/api/boards/${boardId}/columns`, { method: 'POST', body: body({ name }) }),
  deleteColumn: (id) => call(`/api/columns/${id}`, { method: 'DELETE' }),
  addCard: (columnId, title) => call(`/api/columns/${columnId}/cards`, { method: 'POST', body: body({ title, description: '' }) }),
  deleteCard: (id) => call(`/api/cards/${id}`, { method: 'DELETE' }),
  move: (id, columnId, position) => call(`/api/cards/${id}/move`, { method: 'PUT', body: body({ columnId, position }) }),
  history: () => call('/api/history'),
};
