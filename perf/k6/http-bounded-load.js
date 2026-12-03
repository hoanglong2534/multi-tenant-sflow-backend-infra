import http from 'k6/http';
import { check } from 'k6';
import { Rate } from 'k6/metrics';

const baseUrl = __ENV.K6_BASE_URL;
const path = __ENV.K6_PATH || '/actuator/health';
const maxVUs = Number(__ENV.K6_MAX_VUS || 5);
const expectedStatus = Number(__ENV.K6_EXPECTED_STATUS || 200);
const allowExternalTarget = __ENV.K6_ALLOW_EXTERNAL_TARGET === 'true';
const unexpectedStatus = new Rate('unexpected_status');

if (!baseUrl) {
  throw new Error('Set K6_BASE_URL to the API base URL before running this test.');
}
if (!Number.isInteger(maxVUs) || maxVUs < 1 || maxVUs > 10) {
  throw new Error('K6_MAX_VUS must be an integer between 1 and 10.');
}
if (!Number.isInteger(expectedStatus) || expectedStatus < 100 || expectedStatus > 599) {
  throw new Error('K6_EXPECTED_STATUS must be a valid HTTP status code.');
}
if (!path.startsWith('/') || path.includes('?') || path.includes('#')) {
  throw new Error('K6_PATH must be an absolute path without query parameters or fragments.');
}

const baseUrlMatch = baseUrl.match(/^(https?):\/\/(\[[0-9A-Fa-f:]+\]|[A-Za-z0-9.-]+)(?::(\d{1,5}))?\/?$/);
if (!baseUrlMatch || baseUrl.includes('@')) {
  throw new Error('K6_BASE_URL must be an HTTP(S) origin without credentials or URL components.');
}
const hostname = baseUrlMatch[2].replace(/^\[|\]$/g, '').toLowerCase();
const port = baseUrlMatch[3] ? Number(baseUrlMatch[3]) : undefined;
if (port !== undefined && (port < 1 || port > 65535)) {
  throw new Error('K6_BASE_URL port must be between 1 and 65535.');
}
const isLocalTarget = ['localhost', '127.0.0.1', '::1'].includes(hostname);
if (!isLocalTarget && !allowExternalTarget) {
  throw new Error('External targets require explicit K6_ALLOW_EXTERNAL_TARGET=true.');
}
const requestUrl = `${baseUrl.replace(/\/$/, '')}${path}`;

export const options = {
  scenarios: {
    bounded_load: {
      executor: 'ramping-vus',
      startVUs: 1,
      stages: [
        { duration: '30s', target: Math.min(5, maxVUs) },
        { duration: '60s', target: maxVUs },
        { duration: '30s', target: 0 },
      ],
      gracefulRampDown: '10s',
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<1000'],
    http_req_failed: ['rate<0.01'],
    unexpected_status: ['rate<0.01'],
  },
};

export default function () {
  const headers = { Accept: 'application/json' };
  if (__ENV.K6_AUTH_TOKEN) {
    headers.Authorization = `Bearer ${__ENV.K6_AUTH_TOKEN}`;
  }

  const response = http.get(requestUrl, {
    headers,
    tags: { endpoint: path },
  });
  const expected = response.status === expectedStatus;
  unexpectedStatus.add(!expected);
  check(response, {
    [`status is ${expectedStatus}`]: () => expected,
  });
}
