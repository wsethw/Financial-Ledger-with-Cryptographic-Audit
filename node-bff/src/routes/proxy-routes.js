const express = require('express');
const { createProxyMiddleware } = require('http-proxy-middleware');
const { config } = require('../config');
const { balanceCacheKey, redis } = require('../services/redis-client');
const { requireAuth } = require('../middleware/authentication');
const { validate } = require('../middleware/validation');
const { monetaryCommandSchema, transferCommandSchema, auditParamSchema } = require('../validation/schemas');

const router = express.Router();

const ledgerProxyOptions = {
  target: config.JAVA_LEDGER_URL,
  changeOrigin: true,
  proxyTimeout: 10000,
  timeout: 10000,
  onProxyReq(proxyReq, req) {
    proxyReq.setHeader('x-request-id', req.id);

    if (req.body && Object.keys(req.body).length > 0) {
      const bodyData = JSON.stringify(req.body);
      proxyReq.setHeader('content-type', 'application/json');
      proxyReq.setHeader('content-length', Buffer.byteLength(bodyData));
      proxyReq.write(bodyData);
    }
  },
  onError(error, req, res) {
    req.log.error({ err: error }, 'ledger proxy failed');
    if (!res.headersSent) {
      res.status(502).json({
        code: 'LEDGER_UPSTREAM_ERROR',
        message: 'The ledger control plane is temporarily unavailable.',
        requestId: req.id
      });
    }
  }
};

const auditProxyOptions = {
  target: config.AUDIT_SERVICE_URL,
  changeOrigin: true,
  proxyTimeout: 10000,
  timeout: 10000,
  onProxyReq(proxyReq, req) {
    proxyReq.setHeader('x-request-id', req.id);
  },
  onError(error, req, res) {
    req.log.error({ err: error }, 'audit proxy failed');
    if (!res.headersSent) {
      res.status(502).json({
        code: 'AUDIT_UPSTREAM_ERROR',
        message: 'The audit verification service is temporarily unavailable.',
        requestId: req.id
      });
    }
  }
};

function invalidateBalanceCache(extractor) {
  return async (req, _res, next) => {
    try {
      const keys = extractor(req).map(balanceCacheKey);
      if (keys.length > 0) {
        await redis.del(...keys);
      }
      next();
    } catch (error) {
      next(error);
    }
  };
}

router.post(
  '/api/wallet/credit',
  requireAuth,
  validate(monetaryCommandSchema),
  invalidateBalanceCache((req) => [req.body.accountId]),
  createProxyMiddleware({
    ...ledgerProxyOptions,
    pathRewrite: { '^/api/wallet/credit$': '/api/ledger/credit' }
  })
);

router.post(
  '/api/wallet/debit',
  requireAuth,
  validate(monetaryCommandSchema),
  invalidateBalanceCache((req) => [req.body.accountId]),
  createProxyMiddleware({
    ...ledgerProxyOptions,
    pathRewrite: { '^/api/wallet/debit$': '/api/ledger/debit' }
  })
);

router.post(
  '/api/wallet/transfer',
  requireAuth,
  validate(transferCommandSchema),
  invalidateBalanceCache((req) => [req.body.fromAccountId, req.body.toAccountId]),
  createProxyMiddleware({
    ...ledgerProxyOptions,
    pathRewrite: { '^/api/wallet/transfer$': '/api/ledger/transfer' }
  })
);

router.get(
  '/api/audit/verify/:blockId',
  requireAuth,
  validate(auditParamSchema, 'params'),
  createProxyMiddleware({
    ...auditProxyOptions,
    pathRewrite: { '^/api/audit/verify': '/api/audit/verify' }
  })
);

module.exports = { proxyRouter: router };
