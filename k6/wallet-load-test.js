import http from 'k6/http';
import { check, fail, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
// Matches DevDataSeeder.DEMO_PASSWORD.
const DEMO_PASSWORD = __ENV.DEMO_PASSWORD || 'DemoPass123!';

const transferDuration = new Trend('wallet_transfer_duration_ms');
const deadlockErrors = new Counter('wallet_deadlock_errors');
const idempotencyHits = new Counter('wallet_idempotency_replays');

export const options = {
  scenarios: {
    // Opposite-direction concurrent transfers (A -> B and B -> A) to verify ORDER BY id ASC FOR UPDATE prevents deadlocks.
    concurrent_opposite_transfers: {
      executor: 'ramping-vus',
      exec: 'oppositeDirectionTransfer',
      startVUs: 2,
      stages: [
        { duration: '10s', target: 10 },
        { duration: '20s', target: 10 },
        { duration: '5s', target: 0 },
      ],
    },
    // Repeated Idempotency-Key replay check.
    idempotency_replay: {
      executor: 'constant-vus',
      exec: 'idempotencyReplay',
      vus: 2,
      duration: '20s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    wallet_transfer_duration_ms: ['p(95)<750'],
    wallet_deadlock_errors: ['count==0'],
  },
};

function jsonHeaders(token, extra = {}) {
  return {
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...extra,
    },
  };
}

function login(email, password) {
  const res = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({ email, password }),
    jsonHeaders(null),
  );
  if (res.status !== 200) {
    fail(`Login failed for ${email}: ${res.status} ${res.body}`);
  }
  return res.json();
}

function topup(token, amount, key) {
  const res = http.post(
    `${BASE_URL}/api/v1/topups`,
    JSON.stringify({ amount }),
    jsonHeaders(token, { 'Idempotency-Key': key }),
  );
  if (res.status !== 200 && res.status !== 201) {
    fail(`Topup failed: ${res.status} ${res.body}`);
  }
}

function requestAndReadEmailOtp(token, recipient, amount) {
  const otpRes = http.post(
    `${BASE_URL}/api/v1/transfers/otp`,
    JSON.stringify({ recipient, amount }),
    jsonHeaders(token),
  );
  if (otpRes.status !== 200) {
    return { challengeId: null, otp: null, status: otpRes.status };
  }
  const otpBody = otpRes.json();
  if (otpBody.method === 'NONE') {
    return { challengeId: null, otp: null, status: 200 };
  }
  // The notification service stores the email a moment after the request, so ask until it is there. Several VUs
  // share one account and emails arrive in batches, so the right one can be far from the top.
  let match = null;
  for (let attempt = 0; !match && attempt < 40; attempt++) {
    if (attempt > 0) {
      sleep(0.25);
    }
    const mailRes = http.get(`${BASE_URL}/api/v1/mailbox?limit=50`, jsonHeaders(token));
    if (mailRes.status !== 200) {
      return { challengeId: otpBody.challengeId, otp: null, status: mailRes.status };
    }
    match = mailRes.json().find((m) => m.body && m.body.includes(otpBody.reference));
  }
  const codeMatch = match ? match.body.match(/\b(\d{6})\b/) : null;
  return {
    challengeId: otpBody.challengeId,
    otp: codeMatch ? codeMatch[1] : null,
    status: 200,
  };
}

export function setup() {
  const alice = login('alice@wallet.demo', DEMO_PASSWORD);
  const bob = login('bob@wallet.demo', DEMO_PASSWORD);
  const admin = login('admin@wallet.demo', DEMO_PASSWORD);

  const seedRun = Date.now();
  topup(alice.accessToken, 50000, `k6-seed-alice-${seedRun}`);
  topup(bob.accessToken, 50000, `k6-seed-bob-${seedRun}`);

  return {
    aliceToken: alice.accessToken,
    bobToken: bob.accessToken,
    adminToken: admin.accessToken,
    // Seeded KBANK & SCB accounts from DevDataSeeder
    aliceRecipient: { type: 'BANK_ACCOUNT', bankCode: '004', value: '1111111111' },
    bobRecipient: { type: 'BANK_ACCOUNT', bankCode: '014', value: '2222222222' },
  };
}

export function oppositeDirectionTransfer(data) {
  const isAliceToBob = __VU % 2 === 0;
  const token = isAliceToBob ? data.aliceToken : data.bobToken;
  const recipient = isAliceToBob ? data.bobRecipient : data.aliceRecipient;
  const amount = 10.0;
  const key = `k6-opp-${__VU}-${__ITER}-${Date.now()}`;

  const { challengeId, otp } = requestAndReadEmailOtp(token, recipient, amount);
  const payload = {
    recipient,
    amount,
    note: `k6 opposite VU ${__VU}`,
    ...(challengeId ? { otpChallengeId: challengeId } : {}),
    ...(otp ? { otp } : {}),
  };

  const started = Date.now();
  const res = http.post(
    `${BASE_URL}/api/v1/transfers`,
    JSON.stringify(payload),
    jsonHeaders(token, { 'Idempotency-Key': key }),
  );
  transferDuration.add(Date.now() - started);

  if (res.status >= 500 && res.body && res.body.toLowerCase().includes('deadlock')) {
    deadlockErrors.add(1);
  }

  check(res, {
    'transfer succeeded (200/201)': (r) => r.status === 200 || r.status === 201,
  });
}

export function idempotencyReplay(data) {
  const amount = 5.0;
  const key = `k6-idem-${__VU}-${__ITER}-${Date.now()}`;
  const { challengeId, otp } = requestAndReadEmailOtp(data.aliceToken, data.bobRecipient, amount);

  const body = JSON.stringify({
    recipient: data.bobRecipient,
    amount,
    note: 'k6 idempotency replay',
    ...(challengeId ? { otpChallengeId: challengeId } : {}),
    ...(otp ? { otp } : {}),
  });

  const first = http.post(
    `${BASE_URL}/api/v1/transfers`,
    body,
    jsonHeaders(data.aliceToken, { 'Idempotency-Key': key }),
  );
  const second = http.post(
    `${BASE_URL}/api/v1/transfers`,
    body,
    jsonHeaders(data.aliceToken, { 'Idempotency-Key': key }),
  );

  const ok = check(second, {
    'replay returned same status': (r) => r.status === first.status && (r.status === 200 || r.status === 201),
    'replay returned same transferId': (r) =>
      first.status < 300 && r.status < 300 && r.json('transferId') === first.json('transferId'),
  });
  if (ok) {
    idempotencyHits.add(1);
  }
}

export function teardown(data) {
  const recon = http.post(
    `${BASE_URL}/api/v1/admin/reconciliation`,
    '{}',
    jsonHeaders(data.adminToken),
  );
  const passed = check(recon, {
    'reconciliation returned 200': (r) => r.status === 200,
    'zero ledger mismatches after load': (r) => r.status === 200 && r.json('mismatchCount') === 0,
    // Transfer pairs and reversal pairs must stay balanced under concurrency (system-wide double entry).
    'double-entry pairs balanced after load': (r) =>
      r.status === 200 &&
      (r.json('invariants') || [])
        .filter((c) => c.name === 'TRANSFER_PAIRS' || c.name === 'REVERSAL_PAIRS')
        .every((c) => c.violations === 0),
  });
  if (!passed) {
    fail(`Ledger reconciliation failed after load test: ${recon.status} ${recon.body}`);
  }
}
