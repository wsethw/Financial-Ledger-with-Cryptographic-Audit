function validate(schema, source = 'body') {
  return (req, _res, next) => {
    const result = schema.safeParse(req[source]);
    if (!result.success) {
      const error = new Error('Request validation failed.');
      error.statusCode = 400;
      error.code = 'VALIDATION_ERROR';
      error.details = result.error.issues.map((issue) => `${issue.path.join('.')}: ${issue.message}`);
      return next(error);
    }

    req[source] = result.data;
    return next();
  };
}

module.exports = { validate };
