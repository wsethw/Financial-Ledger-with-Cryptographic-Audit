const test = require('node:test');
const assert = require('node:assert/strict');
const { issueDemoToken, verifyAccessToken } = require('../src/services/token-service');

test('issueDemoToken returns a verifiable JWT with expected claims', () => {
  const token = issueDemoToken();
  const claims = verifyAccessToken(token);

  assert.equal(claims.sub, 'demo-operator');
  assert.equal(claims.iss, 'ledger-bff');
  assert.equal(claims.aud, 'ledger-clients');
  assert.ok(claims.scope.includes('wallet:write'));
});
