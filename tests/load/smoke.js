import http from 'k6/http';
import { check, sleep } from 'k6';

/**
 * k6 staging smoke & load script (SDPRG 09.06).
 * Run ONLY against staging or local servers — NEVER production without written approval.
 * Usage: k6 run -e BASE_URL=http://localhost:8080 tests/load/smoke.js
 */
export const options = {
  stages: [
    { duration: '15s', target: 10 },
    { duration: '30s', target: 25 },
    { duration: '15s', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<500'],
    http_req_failed: ['rate<0.01'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export default function () {
  const health = http.get(`${BASE_URL}/ready`);
  check(health, { 'ready is 200': (r) => r.status === 200 });

  const langs = http.get(`${BASE_URL}/api/v1/languages`);
  check(langs, { 'languages is 200': (r) => r.status === 200 });

  sleep(1);
}
