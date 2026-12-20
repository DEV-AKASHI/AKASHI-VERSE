/** A settled operation must not leave its timeout alive. */
async function withTimeout(promise, ms = 8500, fallback = null) {
  let timer;
  try {
    return await Promise.race([
      promise,
      new Promise(resolve => { timer = setTimeout(() => resolve(fallback), Math.max(0, ms)); }),
    ]);
  } finally {
    clearTimeout(timer);
  }
}

/** Return playable results shortly after the first success instead of waiting for broken mirrors. */
function collectReady(tasks, { timeoutMs = 12000, graceMs = 400, qualityGraceMs = 1800, isPreferred = () => true, concurrency = 2, signal } = {}) {
  if (tasks.length === 0) return Promise.resolve([]);
  return new Promise(resolve => {
    const values = [];
    let pending = tasks.length;
    let done = false;
    let grace;
    let preferredReceived = false;
    let cursor = 0;
    const controller = new AbortController();
    const finish = () => {
      if (done) return;
      done = true;
      clearTimeout(deadline);
      clearTimeout(grace);
      signal?.removeEventListener('abort', finish);
      controller.abort();
      resolve(values.slice());
    };
    const deadline = setTimeout(finish, timeoutMs);
    signal?.addEventListener('abort', finish, { once: true });
    // Eager promises are already running: observe failures even when cancelled
    // before startup, or while earlier queued work is still in progress.
    for (const task of tasks) if (typeof task !== 'function') Promise.resolve(task).catch(() => {});
    if (signal?.aborted) { finish(); return; }
    const run = task => {
      Promise.resolve().then(() => done ? null : typeof task === 'function' ? task(controller.signal) : task).then(value => {
        if (!done && value != null) {
          values.push(value);
          // Give a known higher quality a short opportunity without waiting for dead mirrors.
          if (!preferredReceived && isPreferred(value)) {
            preferredReceived = true;
            clearTimeout(grace);
            grace = setTimeout(finish, graceMs);
          } else if (!grace) {
            grace = setTimeout(finish, qualityGraceMs);
          }
        }
      }).catch(() => {}).finally(() => {
        if (--pending === 0) finish();
        else if (!done && cursor < tasks.length) run(tasks[cursor++]);
      });
    };
    // Existing callers can supply promises; factory callers gain bounded, cancellable work.
    const workers = tasks.some(task => typeof task !== 'function') ? tasks.length : Math.max(1, Math.min(concurrency, tasks.length));
    for (let index = 0; index < workers; index++) run(tasks[cursor++]);
  });
}

module.exports = { withTimeout, collectReady };
