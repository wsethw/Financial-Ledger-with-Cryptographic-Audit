const { config } = require('../config');

async function fetchJson(url, options = {}) {
  const response = await fetch(url, {
    ...options,
    headers: {
      accept: 'application/json',
      ...(options.headers || {})
    },
    signal: options.signal || AbortSignal.timeout(10000)
  });

  const contentType = response.headers.get('content-type') || '';
  const payload = contentType.includes('application/json')
    ? await response.json()
    : await response.text();

  if (!response.ok) {
    const error = new Error(extractMessage(payload, response.statusText));
    error.statusCode = response.status;
    error.payload = payload;
    throw error;
  }

  return payload;
}

function extractMessage(payload, fallback) {
  if (typeof payload === 'string' && payload.trim()) {
    return payload;
  }

  if (payload && typeof payload === 'object') {
    return payload.message || payload.code || fallback;
  }

  return fallback;
}

function ledgerUrl(pathname) {
  return `${config.JAVA_LEDGER_URL}${pathname}`;
}

function auditUrl(pathname) {
  return `${config.AUDIT_SERVICE_URL}${pathname}`;
}

module.exports = {
  fetchJson,
  ledgerUrl,
  auditUrl
};
