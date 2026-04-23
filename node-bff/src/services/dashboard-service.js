const { fetchJson, ledgerUrl, auditUrl } = require('./upstream-client');

async function getAccounts(requestId) {
  return fetchJson(ledgerUrl('/api/ledger/accounts'), {
    headers: { 'x-request-id': requestId }
  });
}

async function getTransactions(limit, requestId) {
  const params = new URLSearchParams({ limit: String(limit) });
  return fetchJson(ledgerUrl(`/api/ledger/transactions?${params.toString()}`), {
    headers: { 'x-request-id': requestId }
  });
}

async function getAuditBlocks(limit, requestId) {
  const params = new URLSearchParams({ limit: String(limit) });
  return fetchJson(auditUrl(`/api/audit/blocks?${params.toString()}`), {
    headers: { 'x-request-id': requestId }
  });
}

async function getSystemHealth(requestId) {
  const [ledgerHealth, auditHealth] = await Promise.allSettled([
    fetch(`${ledgerUrl('/actuator/health')}`, {
      headers: { 'x-request-id': requestId },
      signal: AbortSignal.timeout(5000)
    }),
    fetch(`${auditUrl('/health')}`, {
      headers: { 'x-request-id': requestId },
      signal: AbortSignal.timeout(5000)
    })
  ]);

  return {
    ledger: normalizeHealth(ledgerHealth),
    audit: normalizeHealth(auditHealth)
  };
}

async function getOverview(requestId) {
  const [accounts, transactions, auditBlocks, health] = await Promise.all([
    getAccounts(requestId),
    getTransactions(12, requestId),
    getAuditBlocks(6, requestId),
    getSystemHealth(requestId)
  ]);

  const totalBalance = accounts.reduce((sum, account) => sum + Number(account.balance), 0);
  const completedTransactions = transactions.filter((item) => item.status === 'COMPLETED').length;
  const failedTransactions = transactions.filter((item) => item.status === 'FAILED').length;

  return {
    generatedAt: new Date().toISOString(),
    metrics: {
      totalBalance: totalBalance.toFixed(4),
      accountCount: accounts.length,
      completedTransactions,
      failedTransactions,
      recentAuditBlocks: auditBlocks.length
    },
    health,
    accounts,
    recentTransactions: transactions,
    recentAuditBlocks: auditBlocks
  };
}

function normalizeHealth(result) {
  if (result.status === 'rejected') {
    return {
      status: 'DOWN',
      message: result.reason.message
    };
  }

  return {
    status: result.value.ok ? 'UP' : 'DEGRADED',
    code: result.value.status
  };
}

module.exports = {
  getAccounts,
  getTransactions,
  getAuditBlocks,
  getOverview,
  getSystemHealth
};
