# k6 API journeys

These scripts are intentionally read-only except for the tenant login request. Start
with the smoke profile against a local port-forward or staging environment. Do not run
load tests against production or real customer tenants.

## Public discovery smoke/load

This checks two public read endpoints: the public package catalogue and a tenant's
login branding. It does not need credentials.

```bash
K6_ORG_BASE_URL=http://127.0.0.1:18082 \
K6_AUTH_BASE_URL=http://127.0.0.1:18081 \
K6_TENANT_CODE=ptit \
k6 run perf/k6/public-api-journey.js
```

Default profile is a 10-second, one-VU smoke test. To run the bounded ramp profile,
first ensure this is a dedicated test/staging environment:

```bash
K6_ORG_BASE_URL=https://staging.example.test \
K6_AUTH_BASE_URL=https://staging.example.test \
K6_TENANT_CODE=ptit \
K6_ALLOW_EXTERNAL_TARGET=true \
K6_PROFILE=load \
K6_MAX_VUS=5 \
k6 run perf/k6/public-api-journey.js
```

The load profile ramps to at most 5 VUs by default and caps at 10 VUs.

## Authenticated tenant read journey

This signs in once per virtual user and reuses that user's JWT to read current identity,
profile, users, forms, workflows, and the user's own tickets. Point each base URL at the
matching service (for example, separate `kubectl port-forward` sessions); use dedicated
test accounts and a non-production tenant.

```bash
K6_AUTH_BASE_URL=http://127.0.0.1:18081 \
K6_ORG_BASE_URL=http://127.0.0.1:18082 \
K6_FORM_BASE_URL=http://127.0.0.1:18083 \
K6_WORKFLOW_BASE_URL=http://127.0.0.1:18084 \
K6_TICKET_BASE_URL=http://127.0.0.1:18085 \
K6_TENANT_CODE=ptit \
K6_USERNAME="$SFLOW_TEST_USERNAME" \
K6_PASSWORD="$SFLOW_TEST_PASSWORD" \
k6 run perf/k6/tenant-read-journey.js
```

The default is a 10-second, one-VU smoke test. For a bounded staging load, set
`K6_PROFILE=load K6_MAX_VUS=5` after confirming database, CPU, and memory headroom.
The test never prints credentials or response bodies. Login is performed once per VU
to avoid repeatedly exercising password hashing and rate limits during read traffic.

## Mail queue

There is deliberately no k6 mail-enqueue load script yet. Enqueue endpoints can send
real password or credential emails, and the mail worker is not deployed in the current
cluster. Test queue throughput only in staging with a mail sink (such as Mailpit), an
isolated test tenant/account, and a dedicated safe enqueue fixture. Measure API enqueue
latency alongside pending/failed counts and time-to-drain; do not load-test the
administrative `send-next` endpoint because it may send an existing real outbox message.
