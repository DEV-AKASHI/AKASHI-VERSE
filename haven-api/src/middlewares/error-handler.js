const { ApiError } = require('../utils/api-error');

function errorHandler(error, _req, res, next) {
  if (res.writableEnded || res.destroyed) return;
  if (res.headersSent) return next(error);
  const candidate = error.statusCode ?? error.status;
  const statusCode = Number.isInteger(candidate) && candidate >= 400 && candidate <= 599 ? candidate : 500;
  const parserMessages = {
    'entity.parse.failed': 'JSON de solicitud no valido',
    'entity.too.large': 'Cuerpo de solicitud demasiado grande',
    'encoding.unsupported': 'Codificacion de solicitud no soportada',
    'charset.unsupported': 'Codificacion de solicitud no soportada',
    'request.size.invalid': 'Longitud de solicitud no valida',
    'request.aborted': 'Solicitud interrumpida',
  };
  const response = {
    success: false,
    message: parserMessages[error.type] || (error instanceof ApiError ? error.message :
      statusCode < 500 ? 'Solicitud no valida' : 'Error interno del servidor'),
  };
  if (process.env.NODE_ENV !== 'production' && error instanceof ApiError && error.details) response.error = error.details;
  res.status(statusCode).json(response);
}

module.exports = { errorHandler };
