const { createServer } = require('node:http');
const { createApp } = require('./app');
const { config } = require('./config');
const { logger } = require('./logger');
const { redis } = require('./services/redis-client');

async function start() {
  const app = createApp();
  const server = createServer(app);

  await new Promise((resolve) => {
    server.listen(config.PORT, resolve);
  });

  logger.info({ port: config.PORT }, 'node-bff started');
  registerShutdown(server);
}

function registerShutdown(server) {
  const shutdown = async (signal) => {
    logger.info({ signal }, 'shutting down node-bff');
    await new Promise((resolve) => server.close(resolve));
    await redis.quit();
    process.exit(0);
  };

  process.once('SIGINT', shutdown);
  process.once('SIGTERM', shutdown);
}

module.exports = { start };
