import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 20,
  duration: '30s',
  thresholds: {
    http_req_duration: ['p(95)<200'],
    http_req_failed: ['rate<0.01'],
  },
};

// Through the gateway, like any client (results before ADR 0007 hit order-api directly on /orders).
const BASE = __ENV.BASE_URL || 'http://localhost:8080';

export default function () {
  const res = http.post(
    `${BASE}/api/orders`,
    JSON.stringify({ customer: `customer-${__VU}`, amount: 99.9 }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  check(res, { 'status 201': (r) => r.status === 201 });
  sleep(0.1);
}
