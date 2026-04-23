const { randomUUID } = require('node:crypto');

function requestContext(req, res, next) {
  const requestId = req.headers['x-request-id'] || randomUUID();
  req.id = requestId;
  res.setHeader('x-request-id', requestId);
  next();
}

module.exports = { requestContext };
