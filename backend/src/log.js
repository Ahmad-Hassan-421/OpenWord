const write = (level, stream) => (message, error) => {
  const detail = error ? ` ${error.stack ?? error}` : '';
  stream.write(`${new Date().toISOString()} ${level} ${message}${detail}\n`);
};

const quiet = process.env.LOG_LEVEL === 'silent';
const noop = () => {};

export const log = {
  info: quiet ? noop : write('INFO', process.stdout),
  warn: quiet ? noop : write('WARN', process.stderr),
  error: quiet ? noop : write('ERROR', process.stderr),
};
