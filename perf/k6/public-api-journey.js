import http from 'k6/http';
import { check, group, sleep } from 'k6';

const orgOrigin = __ENV.K6_ORG_BASE_URL;
const authOrigin = __ENV.K6_AUTH_BASE_URL;
const tenantCode = __ENV.K6_TENANT_CODE;
const profile = __ENV.K6_PROFILE || 'smoke';
const maxVUs = Number(__ENV.K6_MAX_VUS || 5);
const allowExternalTarget = __ENV.K6_ALLOW_EXTERNAL_TARGET === 'true';

if (!orgOrigin || !authOrigin || !tenantCode) {
  throw new Error('Set K6_ORG_BASE_URL, K6_AUTH_BASE_URL, and K6_TENANT_CODE.');
}
if (!Number.isInteger(maxVUs) || maxVUs < 1 || maxVUs > 10) {
  throw new Error('K6_MAX_VUS must be an integer between 1 and 10.');
}

for (const [service, origin] of Object.entries({ org: orgOrigin, auth: authOrigin })) {
  const originMatch = origin.match(
    /^(https?):\/\/(\[[0-9A-Fa-f:]+\]|[A-Za-z0-9.-]+)(?::(\d{1,5}))?\/?$/,
  );
  if (!originMatch || origin.includes('@')) {
    throw new Error(`${service} base URL must be an HTTP(S) origin without credentials or URL components.`);
  }
  const hostname = originMatch[2].replace(/^\[|\]$/g, '').toLowerCase();
  const port = originMatch[3] ? Number(originMatch[3]) : undefined;
  if (port !== undefined && (port < 1 || port > 65535)) {
    throw new Error(`${service} base URL port must be between 1 and 65535.`);
  }
  if (!['localhost', '127.0.0.1', '::1'].includes(hostname) && !allowExternalTarget) {
    throw new Error('External targets require explicit K6_ALLOW_EXTERNAL_TARGET=true.');
  }
}
if (!/^[a-zA-Z0-9-]{1,63}$/.test(tenantCode)) {
  throw new Error('K6_TENANT_CODE must contain only letters, digits, or hyphens.');
}
if (!['smoke', 'load'].includes(profile)) {
  throw new Error('K6_PROFILE must be smoke or load.');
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
    public_read_journey: {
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

function getSuccessfulApi(origin, path, name) {
  const response = http.get(`${origin.replace(/\/$/, '')}${path}`, {
    headers: { Accept: 'application/json' },
    tags: { journey: 'public-read', endpoint: name },
  });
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
  return response;
}

export default function () {
  group('public discovery and tenant sign-in entry', () => {
    getSuccessfulApi(orgOrigin, '/api/public/packages', 'public_packages');
    sleep(0.5);
    getSuccessfulApi(
      authOrigin,
      `/api/t/${encodeURIComponent(tenantCode)}/auth/login-info`,
      'tenant_login_info',
    );
  });
  sleep(1 + Math.random() * 2);
}
