const express = require('express');
const { config } = require('../config');
const { requireAuth } = require('../middleware/authentication');
const { validate } = require('../middleware/validation');
const { balanceParamSchema, limitQuerySchema } = require('../validation/schemas');
const { issueDemoToken } = require('../services/token-service');
const { balanceCacheKey, redis } = require('../services/redis-client');
const { fetchJson, ledgerUrl } = require('../services/upstream-client');
const { getAccounts, getTransactions, getAuditBlocks, getOverview, getSystemHealth } = require('../services/dashboard-service');

const router = express.Router();

router.get('/health', async (_req, res) => {
  try {
    const pong = await redis.ping();
    res.json({
      status: 'ok',
      redis: pong
    });
  } catch (error) {
    res.status(503).json({
      status: 'degraded',
      message: error.message
    });
  }
});

router.get('/api/auth/demo-token', (_req, res) => {
  res.json({
    token: issueDemoToken(),
    sampleAccounts: {
      primary: config.SAMPLE_ACCOUNT_ID,
      counterparty: config.COUNTERPART_ACCOUNT_ID
    }
  });
});

router.get('/api/wallet/balance/:userId', requireAuth, validate(balanceParamSchema, 'params'), async (req, res, next) => {
  const { userId } = req.params;
  const cacheKey = balanceCacheKey(userId);

  try {
    const cached = await redis.get(cacheKey);
    if (cached) {
      res.setHeader('x-cache', 'HIT');
      return res.type('application/json').send(cached);
    }

    const payload = await fetchJson(ledgerUrl(`/api/ledger/balance/${userId}`), {
      headers: {
        'x-request-id': req.id
      }
    });

    const serialized = JSON.stringify(payload);
    await redis.set(cacheKey, serialized, 'EX', config.BALANCE_CACHE_TTL_SECONDS);
    res.setHeader('x-cache', 'MISS');
    return res.json(payload);
  } catch (error) {
    return next(error);
  }
});

router.get('/api/accounts', requireAuth, async (req, res, next) => {
  try {
    const accounts = await getAccounts(req.id);
    res.json(accounts);
  } catch (error) {
    next(error);
  }
});

router.get('/api/transactions', requireAuth, validate(limitQuerySchema, 'query'), async (req, res, next) => {
  try {
    const transactions = await getTransactions(req.query.limit, req.id);
    res.json(transactions);
  } catch (error) {
    next(error);
  }
});

router.get('/api/audit/blocks', requireAuth, validate(limitQuerySchema, 'query'), async (req, res, next) => {
  try {
    const blocks = await getAuditBlocks(req.query.limit, req.id);
    res.json(blocks);
  } catch (error) {
    next(error);
  }
});

router.get('/api/system/health', requireAuth, async (req, res, next) => {
  try {
    const health = await getSystemHealth(req.id);
    res.json(health);
  } catch (error) {
    next(error);
  }
});

router.get('/api/system/overview', requireAuth, async (req, res, next) => {
  try {
    const overview = await getOverview(req.id);
    res.json(overview);
  } catch (error) {
    next(error);
  }
});

module.exports = { apiRouter: router };
