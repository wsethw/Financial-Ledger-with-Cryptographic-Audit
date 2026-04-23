const { z } = require('zod');

const accountId = z.string().uuid();
const amount = z.union([z.string(), z.number()])
  .transform((value) => String(value).trim())
  .refine((value) => /^\d{1,15}(\.\d{1,4})?$/.test(value), {
    message: 'Amount must contain up to 15 integer digits and 4 decimal places.'
  })
  .transform((value) => Number.parseFloat(value).toFixed(4))
  .refine((value) => Number(value) > 0, {
    message: 'Amount must be greater than zero.'
  });

const monetaryCommandSchema = z.object({
  accountId,
  amount
});

const transferCommandSchema = z.object({
  fromAccountId: accountId,
  toAccountId: accountId,
  amount,
  idempotencyKey: z.string().min(8).max(128)
}).refine((value) => value.fromAccountId !== value.toAccountId, {
  message: 'Accounts must be different.',
  path: ['toAccountId']
});

const balanceParamSchema = z.object({
  userId: accountId
});

const auditParamSchema = z.object({
  blockId: z.coerce.number().int().positive()
});

const limitQuerySchema = z.object({
  limit: z.coerce.number().int().min(1).max(50).default(10)
});

module.exports = {
  monetaryCommandSchema,
  transferCommandSchema,
  balanceParamSchema,
  auditParamSchema,
  limitQuerySchema
};
