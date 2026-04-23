#!/usr/bin/env node

const { createHmac } = require('node:crypto');
const { spawnSync } = require('node:child_process');

const BFF_BASE_URL = process.env.BFF_BASE_URL || 'http://localhost:3000';
const ACCOUNT_ID = process.env.ACCOUNT_ID || '11111111-1111-1111-1111-111111111111';
const CONCURRENCY = Number(process.env.CONCURRENCY || 100);
const DEBIT_AMOUNT = normalizeDecimal(process.env.DEBIT_AMOUNT || '10.0000');
const JWT_SECRET = process.env.JWT_SECRET || 'super-secret-ledger-key';

async function main() {
  const token = signJwt(
    {
      sub: 'portfolio-tester',
      iss: 'ledger-bff',
      aud: 'ledger-clients',
      scope: ['wallet:read', 'wallet:write']
    },
    JWT_SECRET
  );

  const initialBalance = await getBalance(token);
  const initialUnits = toMinorUnits(initialBalance.balance);
  const debitUnits = toMinorUnits(DEBIT_AMOUNT);
  const totalDebitUnits = debitUnits * BigInt(CONCURRENCY);

  if (initialUnits < totalDebitUnits) {
    throw new Error(
      `Saldo insuficiente para o teste. Saldo inicial=${initialBalance.balance}, débito total necessário=${DEBIT_AMOUNT} x ${CONCURRENCY}.`
    );
  }

  console.log(`Saldo inicial: ${initialBalance.balance} | version=${initialBalance.version}`);
  console.log(`Disparando ${CONCURRENCY} débitos simultâneos de ${DEBIT_AMOUNT} na conta ${ACCOUNT_ID}...`);

  const startedAt = Date.now();
  const requests = Array.from({ length: CONCURRENCY }, async (_, index) => {
    const response = await fetch(`${BFF_BASE_URL}/api/wallet/debit`, {
      method: 'POST',
      headers: {
        authorization: `Bearer ${token}`,
        'content-type': 'application/json'
      },
      body: JSON.stringify({
        accountId: ACCOUNT_ID,
        amount: DEBIT_AMOUNT
      })
    });

    const raw = await response.text();
    return {
      index,
      ok: response.ok,
      status: response.status,
      body: raw
    };
  });

  const results = await Promise.all(requests);
  const durationMs = Date.now() - startedAt;
  const successful = results.filter((result) => result.ok);
  const failed = results.filter((result) => !result.ok);

  const finalBalance = await getBalance(token);
  const finalUnits = toMinorUnits(finalBalance.balance);
  const expectedUnits = initialUnits - totalDebitUnits;

  console.log(`Requisições com sucesso: ${successful.length}`);
  console.log(`Requisições com falha: ${failed.length}`);
  console.log(`Saldo final: ${finalBalance.balance} | version=${finalBalance.version}`);
  console.log(`Tempo total: ${durationMs} ms`);

  if (failed.length > 0) {
    console.error('Falhas detectadas nas respostas:');
    failed.slice(0, 10).forEach((result) => console.error(`  [${result.status}] ${result.body}`));
    process.exitCode = 1;
  }

  if (finalUnits !== expectedUnits) {
    throw new Error(`Saldo final incorreto. Esperado=${fromMinorUnits(expectedUnits)}, obtido=${finalBalance.balance}.`);
  }

  const retryCount = inspectRetryLogs();
  if (retryCount === 0) {
    throw new Error('Nenhum log de retry de optimistic locking foi encontrado no serviço java-ledger.');
  }

  console.log(`Retries detectados no java-ledger: ${retryCount}`);
  console.log('Teste concluído com saldo final consistente e retries de optimistic locking observados.');
}

async function getBalance(token) {
  const response = await fetch(`${BFF_BASE_URL}/api/wallet/balance/${ACCOUNT_ID}`, {
    headers: {
      authorization: `Bearer ${token}`
    }
  });

  const text = await response.text();
  if (!response.ok) {
    throw new Error(`Falha ao consultar saldo: [${response.status}] ${text}`);
  }

  return JSON.parse(text);
}

function inspectRetryLogs() {
  try {
    const command = spawnSync('docker', ['compose', 'logs', 'java-ledger', '--tail', '800'], {
      cwd: process.cwd(),
      encoding: 'utf8'
    });

    if (command.status !== 0) {
      console.warn('Não foi possível coletar logs do docker compose; verifique manualmente o java-ledger.');
      return 0;
    }

    const matches = `${command.stdout}\n${command.stderr}`.match(/Optimistic locking conflict/g);
    return matches ? matches.length : 0;
  } catch (error) {
    console.warn(`Não foi possível coletar logs automaticamente: ${error.message}`);
    return 0;
  }
}

function signJwt(payload, secret) {
  const header = { alg: 'HS256', typ: 'JWT' };
  const now = Math.floor(Date.now() / 1000);
  const fullPayload = {
    ...payload,
    iat: now,
    exp: now + 60 * 60
  };

  const encodedHeader = base64Url(JSON.stringify(header));
  const encodedPayload = base64Url(JSON.stringify(fullPayload));
  const signature = createHmac('sha256', secret)
    .update(`${encodedHeader}.${encodedPayload}`)
    .digest('base64url');

  return `${encodedHeader}.${encodedPayload}.${signature}`;
}

function base64Url(content) {
  return Buffer.from(content).toString('base64url');
}

function normalizeDecimal(value) {
  return Number.parseFloat(value).toFixed(4);
}

function toMinorUnits(value) {
  const [integerPart, decimalPart = ''] = String(value).split('.');
  const normalizedDecimals = `${decimalPart}0000`.slice(0, 4);
  return BigInt(`${integerPart}${normalizedDecimals}`);
}

function fromMinorUnits(value) {
  const negative = value < 0n;
  const absolute = negative ? -value : value;
  const raw = absolute.toString().padStart(5, '0');
  const integerPart = raw.slice(0, -4);
  const decimalPart = raw.slice(-4);
  return `${negative ? '-' : ''}${integerPart}.${decimalPart}`;
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
