const { z } = require('zod');

const envSchema = z.object({
  PORT: z.coerce.number().int().min(1).max(65535).default(3000),
  JAVA_LEDGER_URL: z.string().url().default('http://java-ledger:8080'),
  AUDIT_SERVICE_URL: z.string().url().default('http://dotnet-audit:8081'),
  REDIS_URL: z.string().default('redis://redis-primary:6379'),
  JWT_SECRET: z.string().min(16).default('super-secret-ledger-key'),
  BALANCE_CACHE_TTL_SECONDS: z.coerce.number().int().min(5).max(300).default(15),
  RATE_LIMIT_WINDOW_MS: z.coerce.number().int().min(1000).default(60000),
  RATE_LIMIT_MAX_REQUESTS: z.coerce.number().int().min(10).default(240),
  SAMPLE_ACCOUNT_ID: z.string().uuid().default('11111111-1111-1111-1111-111111111111'),
  COUNTERPART_ACCOUNT_ID: z.string().uuid().default('22222222-2222-2222-2222-222222222222')
});

const config = envSchema.parse(process.env);

module.exports = { config };
