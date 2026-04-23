const { verifyAccessToken } = require('../services/token-service');

function requireAuth(req, res, next) {
  const authorization = req.headers.authorization || '';
  const [, token] = authorization.split(' ');

  if (!token) {
    return res.status(401).json({
      code: 'UNAUTHORIZED',
      message: 'Authentication is required to access the ledger.'
    });
  }

  try {
    req.auth = verifyAccessToken(token);
    return next();
  } catch (_error) {
    return res.status(401).json({
      code: 'INVALID_TOKEN',
      message: 'The provided access token is invalid or expired.'
    });
  }
}

module.exports = { requireAuth };
