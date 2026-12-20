const { ApiError } = require('../utils/api-error');

// This is an absolute response budget; socket inactivity timeouts alone do not
// bound a handler (or a client slowly uploading JSON).
function requestLifecycle({ timeoutMs = 30000 } = {}) {
  if (!Number.isFinite(timeoutMs) || timeoutMs <= 0) throw new TypeError('Invalid request timeout');
  return (req, res, next) => {
    const controller = new AbortController();
    req.signal = controller.signal;
    const originalJson = res.json;
    res.json = function (body) {
      if (res.writableEnded || res.destroyed) return res;
      return originalJson.call(this, body);
    };
    const cleanup = () => {
      clearTimeout(timer);
      req.removeListener('aborted', disconnected);
      res.removeListener('close', closed);
      res.removeListener('finish', cleanup);
    };
    const disconnected = () => {
      cleanup();
      controller.abort(new ApiError(499, 'Cliente desconectado'));
    };
    const closed = () => {
      if (!res.writableFinished) disconnected();
      else cleanup();
    };
    const timer = setTimeout(() => {
      const error = new ApiError(504, 'Tiempo de espera de la solicitud agotado');
      // Send before notifying subscribers so an abort rejection cannot replace
      // the timeout response. A partial response cannot become valid JSON.
      if (!res.headersSent) res.status(504).json({ success: false, message: error.message });
      else res.destroy();
      cleanup();
      controller.abort(error);
    }, timeoutMs);
    timer.unref();
    req.once('aborted', disconnected);
    res.once('close', closed);
    res.once('finish', cleanup);
    next();
  };
}

module.exports = { requestLifecycle };
