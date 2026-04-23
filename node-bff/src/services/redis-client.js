const Redis = require('ioredis');
const { config } = require('../config');

const redis = new Redis(config.REDIS_URL, {
  maxRetriesPerRequest: 2,
  enableReadyCheck: true,
  lazyConnect: false
});

function balanceCacheKey(accountId) {
  return `ledger:balance:${accountId}`;
}

module.exports = { redis, balanceCacheKey };
