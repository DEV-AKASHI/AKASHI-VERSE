/** Share concurrent work only. Signed playback URLs and failures are never cached. */
const { ApiError } = require('./api-error');

function singleFlight({ timeoutMs = 30000 } = {}) {
  if (!Number.isFinite(timeoutMs) || timeoutMs <= 0) throw new TypeError('Invalid shared work timeout');
  const pending = new Map();
  return function run(key, operation) {
    if (pending.has(key)) return pending.get(key);
    let timer;
    const controller = new AbortController();
    const result = Promise.race([
      Promise.resolve().then(() => operation(controller.signal)),
      new Promise((_, reject) => {
        timer = setTimeout(() => {
          const error = new ApiError(504, 'Tiempo de espera de la operacion agotado');
          reject(error);
          controller.abort(error);
        }, timeoutMs);
      }),
    ]).finally(() => {
      clearTimeout(timer);
      if (pending.get(key) === result) pending.delete(key);
    });
    pending.set(key, result);
    return result;
  };
}

module.exports = { singleFlight };
