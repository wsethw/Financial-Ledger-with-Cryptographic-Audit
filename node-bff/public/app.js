const state = {
  token: null,
  accounts: [],
  sampleAccounts: null
};

const elements = {
  metricsGrid: document.getElementById('metricsGrid'),
  accountsState: document.getElementById('accountsState'),
  transactionsState: document.getElementById('transactionsState'),
  blocksState: document.getElementById('blocksState'),
  verifyResult: document.getElementById('verifyResult'),
  healthState: document.getElementById('healthState'),
  lastRefresh: document.getElementById('lastRefresh'),
  operationFeedback: document.getElementById('operationFeedback'),
  auditTrust: document.getElementById('auditTrust'),
  toastRegion: document.getElementById('toastRegion'),
  requestTrust: document.getElementById('requestTrust')
};

document.addEventListener('DOMContentLoaded', async () => {
  bindActions();
  await bootstrap();
});

function bindActions() {
  document.getElementById('refreshOverview').addEventListener('click', refreshOverview);
  document.getElementById('refreshHealth').addEventListener('click', renderHealth);
  document.getElementById('creditForm').addEventListener('submit', (event) => submitOperation(event, '/api/wallet/credit'));
  document.getElementById('debitForm').addEventListener('submit', (event) => submitOperation(event, '/api/wallet/debit'));
  document.getElementById('transferForm').addEventListener('submit', (event) => submitOperation(event, '/api/wallet/transfer'));
  document.getElementById('verifyForm').addEventListener('submit', verifyBlock);
}

async function bootstrap() {
  setLoadingState(elements.metricsGrid, 5);
  setLoadingState(elements.accountsState, 3);
  setLoadingState(elements.transactionsState, 4);
  setLoadingState(elements.blocksState, 3);
  setLoadingState(elements.healthState, 2);
  await fetchDemoToken();
  await refreshOverview();
}

async function fetchDemoToken() {
  const response = await fetch('/api/auth/demo-token');
  const payload = await response.json();
  state.token = payload.token;
  state.sampleAccounts = payload.sampleAccounts;
  elements.requestTrust.textContent = 'Signed demo operator token active';
}

async function refreshOverview() {
  try {
    const overview = await api('/api/system/overview');
    state.accounts = overview.accounts;
    elements.lastRefresh.textContent = `Synced ${formatRelativeTime(overview.generatedAt)}`;
    elements.auditTrust.textContent = overview.recentAuditBlocks.length
      ? `${overview.recentAuditBlocks.length} recent blocks monitored`
      : 'No audit blocks yet';
    renderMetrics(overview.metrics);
    renderAccounts(overview.accounts);
    renderTransactions(overview.recentTransactions);
    renderBlocks(overview.recentAuditBlocks);
    renderHealthCards(overview.health);
    populateAccountSelects(overview.accounts);
  } catch (error) {
    showToast(error.message, 'error');
    showErrorState(elements.metricsGrid, error.message);
  }
}

async function renderHealth() {
  try {
    setLoadingState(elements.healthState, 2);
    const health = await api('/api/system/health');
    renderHealthCards(health);
  } catch (error) {
    showErrorState(elements.healthState, error.message);
  }
}

async function submitOperation(event, endpoint) {
  event.preventDefault();
  const form = event.currentTarget;
  const submitButton = form.querySelector('button[type="submit"]');
  const payload = Object.fromEntries(new FormData(form).entries());

  if (payload.amount) {
    payload.amount = Number(payload.amount).toFixed(4);
  }

  if (endpoint === '/api/wallet/transfer' && !payload.idempotencyKey) {
    payload.idempotencyKey = crypto.randomUUID();
  }

  submitButton.disabled = true;
  setFeedback('Processing request through the control plane...', 'success');

  try {
    const response = await api(endpoint, {
      method: 'POST',
      body: JSON.stringify(payload)
    });

    setFeedback(
      `${response.transactionType} ${response.status.toLowerCase()} for ${formatMoney(response.amount)}. Transaction ${shortId(response.transactionId)}.`,
      response.status === 'FAILED' ? 'error' : 'success'
    );

    if (endpoint === '/api/wallet/transfer') {
      form.querySelector('[name="idempotencyKey"]').value = crypto.randomUUID();
    } else {
      form.reset();
    }

    await refreshOverview();
    showToast('Ledger operation completed.', response.status === 'FAILED' ? 'error' : 'success');
  } catch (error) {
    setFeedback(error.message, 'error');
    showToast(error.message, 'error');
  } finally {
    submitButton.disabled = false;
  }
}

async function verifyBlock(event) {
  event.preventDefault();
  const form = event.currentTarget;
  const blockId = form.querySelector('[name="blockId"]').value;

  if (!blockId) {
    showErrorState(elements.verifyResult, 'Provide a block identifier to verify.');
    return;
  }

  setLoadingState(elements.verifyResult, 2);

  try {
    const result = await api(`/api/audit/verify/${blockId}`);
    renderVerification(result);
    showToast(`Block ${blockId} verified successfully.`, 'success');
  } catch (error) {
    if (error.payload && error.payload.status === 'INTEGRITY_VIOLATION') {
      renderVerification(error.payload);
      showToast(`Integrity violation detected on block ${blockId}.`, 'error');
      return;
    }

    showErrorState(elements.verifyResult, error.message);
  }
}

function renderMetrics(metrics) {
  const items = [
    ['Total Float', formatMoney(metrics.totalBalance)],
    ['Accounts', String(metrics.accountCount)],
    ['Completed Ops', String(metrics.completedTransactions)],
    ['Failed Ops', String(metrics.failedTransactions)],
    ['Audit Blocks', String(metrics.recentAuditBlocks)]
  ];

  elements.metricsGrid.innerHTML = items.map(([label, value]) => `
    <article class="metric-card">
      <span class="metric-card__label">${label}</span>
      <strong>${value}</strong>
    </article>
  `).join('');
}

function renderAccounts(accounts) {
  if (!accounts.length) {
    showEmptyState(elements.accountsState, 'No accounts available in the ledger.');
    return;
  }

  const maxBalance = Math.max(...accounts.map((account) => Number(account.balance)));
  elements.accountsState.innerHTML = `
    <div class="account-grid">
      ${accounts.map((account) => `
        <article class="account-card">
          <span class="status-card__label">Account</span>
          <div class="mono">${account.accountId}</div>
          <strong>${formatMoney(account.balance)}</strong>
          <div class="meta-pill">Version ${account.version}</div>
          <div class="balance-bar" aria-hidden="true">
            <span style="width:${Math.max((Number(account.balance) / maxBalance) * 100, 10)}%"></span>
          </div>
        </article>
      `).join('')}
    </div>
  `;
}

function renderTransactions(transactions) {
  if (!transactions.length) {
    showEmptyState(elements.transactionsState, 'No transaction history has been recorded yet.');
    return;
  }

  elements.transactionsState.innerHTML = `
    <table class="table-shell">
      <thead>
        <tr>
          <th>Type</th>
          <th>Accounts</th>
          <th>Amount</th>
          <th>Status</th>
          <th>Created</th>
          <th>Trace</th>
        </tr>
      </thead>
      <tbody>
        ${transactions.map((item) => `
          <tr>
            <td>${item.transactionType}</td>
            <td>
              <div class="mono">${item.fromAccountId || 'SYSTEM'}</div>
              <div class="mono">${item.toAccountId || 'SYSTEM'}</div>
            </td>
            <td>${formatMoney(item.amount)}</td>
            <td><span class="status-pill ${statusClass(item.status)}">${item.status}</span></td>
            <td>${formatDate(item.createdAt)}</td>
            <td>
              <div class="mono">${shortId(item.transactionId)}</div>
              <div class="mono">${shortId(item.requestId || 'n/a')}</div>
            </td>
          </tr>
        `).join('')}
      </tbody>
    </table>
  `;
}

function renderBlocks(blocks) {
  if (!blocks.length) {
    showEmptyState(elements.blocksState, 'Audit blocks will appear as the .NET worker closes Merkle batches.');
    return;
  }

  elements.blocksState.innerHTML = `
    <div class="blocks-grid">
      ${blocks.map((block) => `
        <article class="block-card">
          <span class="status-card__label">Block ${block.blockId}</span>
          <strong>${block.hashAlgorithm}</strong>
          <div class="mono">${shortId(block.merkleRoot)}</div>
          <p>${block.transactionCount} transactions, ${block.nodeCount} nodes</p>
          <button class="button button--ghost" type="button" data-verify-block="${block.blockId}">Verify block</button>
        </article>
      `).join('')}
    </div>
  `;

  document.querySelectorAll('[data-verify-block]').forEach((button) => {
    button.addEventListener('click', async () => {
      document.querySelector('#verifyForm [name="blockId"]').value = button.dataset.verifyBlock;
      await verifyBlock({ preventDefault() {}, currentTarget: document.getElementById('verifyForm') });
    });
  });
}

function renderHealthCards(health) {
  elements.healthState.innerHTML = `
    <div class="health-stack">
      ${Object.entries(health).map(([name, value]) => `
        <article class="health-card">
          <span class="status-card__label">${name}</span>
          <strong class="status-pill ${healthClass(value.status)}">${value.status}</strong>
          <p>${value.message || `HTTP ${value.code}`}</p>
        </article>
      `).join('')}
    </div>
  `;
}

function renderVerification(result) {
  const isValid = result.status === 'VERIFIED';
  elements.verifyResult.innerHTML = `
    <article class="${isValid ? 'state-empty' : 'state-error'}">
      <h3>${result.status}</h3>
      <p>Stored root: <span class="mono">${result.storedRoot || 'n/a'}</span></p>
      <p>Recalculated root: <span class="mono">${result.recalculatedRoot || 'n/a'}</span></p>
      <p>Transactions: ${result.transactionCount}</p>
      <p>Node mismatches: ${result.nodeMismatchCount}</p>
      <p>Algorithm: ${result.hashAlgorithm || 'n/a'}</p>
    </article>
  `;
}

function populateAccountSelects(accounts) {
  const selects = document.querySelectorAll('[data-account-select]');
  const options = accounts.map((account) => `
    <option value="${account.accountId}">
      ${account.accountId} | ${formatMoney(account.balance)}
    </option>
  `).join('');

  selects.forEach((select, index) => {
    select.innerHTML = options;

    if (state.sampleAccounts) {
      if (select.name === 'fromAccountId' || index === 0) {
        select.value = state.sampleAccounts.primary;
      }
      if (select.name === 'toAccountId') {
        select.value = state.sampleAccounts.counterparty;
      }
    }
  });

  const transferIdempotency = document.querySelector('#transferForm [name="idempotencyKey"]');
  if (transferIdempotency && !transferIdempotency.value) {
    transferIdempotency.value = crypto.randomUUID();
  }
}

function setFeedback(message, tone) {
  elements.operationFeedback.className = `feedback-panel feedback-panel--${tone}`;
  elements.operationFeedback.innerHTML = `
    <div class="feedback-panel__title">${tone === 'success' ? 'Operator feedback' : 'Attention required'}</div>
    <p>${message}</p>
  `;
}

function setLoadingState(target, rows = 3) {
  target.innerHTML = `
    <div class="state-loading">
      ${Array.from({ length: rows }, () => '<div class="skeleton"></div>').join('')}
    </div>
  `;
}

function showErrorState(target, message) {
  target.innerHTML = `
    <div class="state-error">
      <h3>Unable to complete request</h3>
      <p>${message}</p>
    </div>
  `;
}

function showEmptyState(target, message) {
  target.innerHTML = `
    <div class="state-empty">
      <h3>No data yet</h3>
      <p>${message}</p>
    </div>
  `;
}

function showToast(message, tone) {
  const toast = document.createElement('div');
  toast.className = `toast toast--${tone}`;
  toast.textContent = message;
  elements.toastRegion.appendChild(toast);

  setTimeout(() => {
    toast.remove();
  }, 3200);
}

async function api(url, options = {}) {
  const headers = {
    authorization: `Bearer ${state.token}`,
    ...(options.headers || {})
  };

  if (options.body) {
    headers['content-type'] = 'application/json';
  }

  const response = await fetch(url, {
    ...options,
    headers
  });

  const payload = await response.json();
  if (!response.ok) {
    const error = new Error(payload.message || 'Request failed.');
    error.payload = payload;
    throw error;
  }

  return payload;
}

function formatMoney(value) {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 4,
    maximumFractionDigits: 4
  }).format(Number(value));
}

function formatDate(value) {
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(new Date(value));
}

function formatRelativeTime(value) {
  return formatDate(value);
}

function shortId(value) {
  if (!value || value === 'n/a') {
    return 'n/a';
  }
  return String(value).slice(0, 12);
}

function statusClass(status) {
  if (status === 'COMPLETED') {
    return 'status-pill--up';
  }

  if (status === 'FAILED') {
    return 'status-pill--down';
  }

  return 'status-pill--degraded';
}

function healthClass(status) {
  if (status === 'UP') {
    return 'status-pill--up';
  }

  if (status === 'DOWN') {
    return 'status-pill--down';
  }

  return 'status-pill--degraded';
}
