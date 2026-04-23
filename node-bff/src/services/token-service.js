const jwt = require('jsonwebtoken');
const { config } = require('../config');

function issueDemoToken() {
  return jwt.sign(
    {
      sub: 'demo-operator',
      role: 'portfolio-admin',
      scope: ['wallet:read', 'wallet:write', 'audit:read'],
      iss: 'ledger-bff',
      aud: 'ledger-clients'
    },
    config.JWT_SECRET,
    {
      algorithm: 'HS256',
      expiresIn: '4h'
    }
  );
}

function verifyAccessToken(token) {
  return jwt.verify(token, config.JWT_SECRET, {
    algorithms: ['HS256'],
    issuer: 'ledger-bff',
    audience: 'ledger-clients'
  });
}

module.exports = { issueDemoToken, verifyAccessToken };
