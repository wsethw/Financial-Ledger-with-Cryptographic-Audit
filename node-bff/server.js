const { start } = require('./src/server');

start().catch((error) => {
  process.stderr.write(`${error.message}\n`);
  process.exit(1);
});
