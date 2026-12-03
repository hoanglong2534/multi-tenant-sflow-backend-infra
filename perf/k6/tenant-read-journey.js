import http from 'k6/http';
import { check, group, sleep } from 'k6';

const authOrigin = __ENV.K6_AUTH_BASE_URL;
const tenantCode = __ENV.K6_TENANT_CODE;
const username = __ENV.K6_USERNAME;
const password = __ENV.K6_PASSWORD;
const profile = __ENV.K6_PROFILE || 'smoke';
const maxVUs = Number(__ENV.K6_MAX_VUS || 5);
const allowExternalTarget = __ENV.K6_ALLOW_EXTERNAL_TARGET === 'true';
const origins = {
  auth: authOrigin,
  org: __ENV.K6_ORG_BASE_URL,
  forms: __ENV.K6_FORM_BASE_URL,
  workflows: __ENV.K6_WORKFLOW_BASE_URL,
  tickets: __ENV.K6_TICKET_BASE_URL,
};
let accessToken;

if (!tenantCode || !username || !password) {
  throw new Error('Set K6_TENANT_CODE, K6_USERNAME, and K6_PASSWORD for the tenant journey.');
}
if (!Number.isInteger(maxVUs) || maxVUs < 1 || maxVUs > 10) {
  throw new Error('K6_MAX_VUS must be an integer between 1 and 10.');
}
if (!['smoke', 'load'].includes(profile)) {
  throw new Error('K6_PROFILE must be smoke or load.');
}
if (!/^[a-zA-Z0-9-]{1,63}$/.test(tenantCode)) {
  throw new Error('K6_TENANT_CODE must contain only letters, digits, or hyphens.');
}

for (const [service, origin] of Object.entries(origins)) {
  if (!origin) {
    throw new Error(`Set the base URL for ${service} service.`);
  }
  const match = origin.match(/^(https?):\/\/(\[[0-9A-Fa-f:]+\]|[A-Za-z0-9.-]+)(?::(\d{1,5}))?\/?$/);
  if (!match || origin.includes('@')) {
    throw new Error(`${service} base URL must be an HTTP(S) origin without credentials or URL components.`);
  }
  const hostname = match[2].replace(/^\[|\]$/g, '').toLowerCase();
  const port = match[3] ? Number(match[3]) : undefined;
  if (port !== undefined && (port < 1 || port > 65535)) {
    throw new Error(`${service} base URL port must be between 1 and 65535.`);
  }
  if (!['localhost', '127.0.0.1', '::1'].includes(hostname) && !allowExternalTarget) {
    throw new Error('External targets require explicit K6_ALLOW_EXTERNAL_TARGET=true.');
  }
}

const stages =
  profile === 'smoke'
    ? [{ duration: '10s', target: 1 }]
    : [
        { duration: '30s', target: Math.min(5, maxVUs) },
        { duration: '60s', target: maxVUs },
        { duration: '30s', target: 0 },
      ];

export const options = {
  scenarios: {
    tenant_read_journey: {
      executor: 'ramping-vus',
      startVUs: 1,
      stages,
      gracefulRampDown: '5s',
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<1000'],
    http_req_failed: ['rate<0.01'],
    checks: ['rate>0.99'],
  },
};

function checkEnvelope(response, name) {
  let success = false;
  try {
    success = response.json('success') === true;
  } catch (_) {
    success = false;
  }
  check(response, {
    [`${name} returns HTTP 200`]: (result) => result.status === 200,
    [`${name} returns success envelope`]: () => success,
  });
}

function getTenantApi(service, path, name) {
  const response = http.get(`${origins[service].replace(/\/$/, '')}${path}`, {
    headers: {
      Accept: 'application/json',
      Authorization: `Bearer ${accessToken}`,
    },
    tags: { journey: 'tenant-read', service, endpoint: name },
  });
  checkEnvelope(response, name);
}

function loginOncePerVu() {
  if (accessToken) return true;

  const response = http.post(
    `${authOrigin.replace(/\/$/, '')}/api/t/${encodeURIComponent(tenantCode)}/auth/login`,
    JSON.stringify({ username, password }),
    {
      headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      tags: { journey: 'tenant-read', service: 'auth', endpoint: 'tenant_login' },
    },
  );
  let token;
  try {
    token = response.json('data.token');
  } catch (_) {
    token = undefined;
  }
  const loginSucceeded = response.status === 200 && typeof token === 'string' && token.length > 0;
  check(response, {
    'tenant login returns HTTP 200': (result) => result.status === 200,
    'tenant login issues access token': () => loginSucceeded,
  });
  if (loginSucceeded) {
    accessToken = token;
  }
  return loginSucceeded;
}

export default function () {
  if (!loginOncePerVu()) {
    sleep(2);
    return;
  }

  group('tenant read journey', () => {
    getTenantApi('auth', '/api/t/me', 'current_identity');
    sleep(0.3);
    getTenantApi('auth', '/api/t/profile', 'current_profile');
    sleep(0.3);
    getTenantApi('org', '/api/users?page=0&size=20', 'user_list');
    sleep(0.3);
    getTenantApi('forms', '/api/forms?page=0&size=20', 'form_list');
    sleep(0.3);
    getTenantApi('workflows', '/api/workflows?page=0&size=20', 'workflow_list');
    sleep(0.3);
    getTenantApi('tickets', '/api/tickets/mine?page=0&size=20', 'my_tickets');
  });
  sleep(1 + Math.random() * 2);
}
