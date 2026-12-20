function createBrowserSlots(limit = 2) {
  let active = 0;
  const queue = [];
  return {
    get active() { return active; },
    get queued() { return queue.length; },
    acquire({ timeoutMs = 15000, signal } = {}) {
      if (signal?.aborted) return Promise.reject(new DOMException('Resolución cancelada', 'AbortError'));
      if (active < limit) { active++; return Promise.resolve(); }
      return new Promise((resolve, reject) => {
        const cleanup = () => { clearTimeout(entry.timer); signal?.removeEventListener('abort', abort); };
        const remove = error => { const index = queue.indexOf(entry); if (index < 0) return;
          queue.splice(index, 1); cleanup(); reject(error); };
        const abort = () => remove(new DOMException('Resolución cancelada', 'AbortError'));
        const entry = { resolve() { cleanup(); resolve(); } };
        entry.timer = setTimeout(() => remove(new Error('El navegador está ocupado; prueba otra opción')), timeoutMs);
        queue.push(entry);
        signal?.addEventListener('abort', abort, { once: true });
      });
    },
    release() {
      if (active === 0) return;
      const next = queue.shift();
      if (next) next.resolve(); else active--;
    },
  };
}
module.exports = { createBrowserSlots };
