function notFoundHandler(_req, res) {
  res.status(404).json({
    code: 'NOT_FOUND',
    message: 'The requested resource was not found.'
  });
}

function errorHandler(error, req, res, _next) {
  req.log.error({ err: error }, 'request failed');

  const statusCode = Number.isInteger(error.statusCode) ? error.statusCode : 500;
  const safeMessage = statusCode >= 500
    ? 'The platform could not complete the request right now.'
    : error.message;

  res.status(statusCode).json({
    code: error.code || 'BFF_ERROR',
    message: safeMessage,
    requestId: req.id,
    details: Array.isArray(error.details) ? error.details : []
  });
}

module.exports = { errorHandler, notFoundHandler };
