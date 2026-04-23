const pino = require('pino');
const pinoHttp = require('pino-http');

const logger = pino({
  level: process.env.LOG_LEVEL || 'info',
  redact: {
    paths: ['req.headers.authorization', 'response.token'],
    censor: '[REDACTED]'
  }
});

const httpLogger = pinoHttp({
  logger,
  quietReqLogger: true,
  customProps(req) {
    return {
      requestId: req.id
    };
  },
  customSuccessMessage(req, res) {
    return `${req.method} ${req.url} completed with ${res.statusCode}`;
  },
  customErrorMessage(req, res, error) {
    return `${req.method} ${req.url} failed with ${res.statusCode}: ${error.message}`;
  }
});

module.exports = { logger, httpLogger };
