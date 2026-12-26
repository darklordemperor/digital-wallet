// Plays another bank: a separate system with its own memory, which can be slow, fail in the middle or answer twice.
// How it behaves depends on the last four digits of the account, like the card numbers for tests of payment providers:
//   0001  refuses
//   0002  pays, but takes 8 seconds to answer (the wallet has given up waiting by then)
//   0003  pays, and the line is cut before the answer (the first time)
//   0004  decides later: pays after 3 seconds and then reports it twice
//   0005  never decides
//   0006  pays 1.00 less than ordered: a mistake that only the comparison of both sides finds
//   other pays at once
// To see an outage, stop it: docker compose stop other-bank
import { appendFileSync, existsSync, readFileSync } from 'node:fs';
import { createServer } from 'node:http';

const { PORT = '8070', API_KEY = '', CALLBACK_URL = '', DATA_FILE = '/data/transfers.jsonl' } = process.env;
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

// The last line about a transfer counts. A bank that forgets after a restart would pay a repeated order again.
const transfers = new Map();
if (existsSync(DATA_FILE)) {
  for (const line of readFileSync(DATA_FILE, 'utf8').split('\n').filter(Boolean)) {
    const transfer = JSON.parse(line);
    transfers.set(transfer.id, transfer);
  }
}
function save(transfer) {
  appendFileSync(DATA_FILE, JSON.stringify(transfer) + '\n');
  transfers.set(transfer.id, transfer);
  return transfer;
}
const pay = (transfer, amount = transfer.amount) =>
  save({ ...transfer, amount, state: 'COMPLETED', completedAt: new Date().toISOString() });

async function report(id) {
  for (let i = 0; CALLBACK_URL && i < 2; i++) {
    await fetch(CALLBACK_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ id }),
    }).catch((error) => console.log('callback failed', error.message));
  }
}

async function order(id, { accountNumber, amount }, response) {
  const known = transfers.get(id);
  if (known) return known; // also if it was cancelled
  const transfer = { id, amount };
  switch (accountNumber.slice(-4)) {
    case '0001':
      return save({ ...transfer, state: 'REJECTED', reason: 'Account closed' });
    case '0002':
      pay(transfer);
      await sleep(8000);
      return transfers.get(id);
    case '0003':
      pay(transfer);
      response.destroy();
      return null;
    case '0004':
      setTimeout(() => {
        if (transfers.get(id).state === 'PROCESSING') {
          pay(transfer);
          report(id);
        }
      }, 3000);
      return save({ ...transfer, state: 'PROCESSING' });
    case '0005':
      return save({ ...transfer, state: 'PROCESSING' });
    case '0006':
      return pay(transfer, (Number(amount) - 1).toFixed(2));
    default:
      return pay(transfer);
  }
}

function cancel(id) {
  const known = transfers.get(id);
  // Remembered even if the order never came: it may still be on its way.
  return known && known.state !== 'PROCESSING' ? known : save({ id, amount: known?.amount, state: 'CANCELLED' });
}

async function body(request) {
  let text = '';
  for await (const chunk of request) text += chunk;
  return JSON.parse(text);
}

const server = createServer(async (request, response) => {
  const url = new URL(request.url, 'http://other-bank');
  const answer = (status, value) => {
    if (response.destroyed) return;
    response.writeHead(status, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify(value));
  };
  try {
    if (url.pathname === '/health') return answer(200, {});
    if (request.headers.authorization !== `Bearer ${API_KEY}`) return answer(401, {});
    const [, path, id, action] = url.pathname.split('/');
    let result;
    if (request.method === 'PUT' && path === 'transfers') result = await order(id, await body(request), response);
    else if (request.method === 'POST' && action === 'cancel') result = cancel(id);
    else if (request.method === 'GET' && path === 'payments') {
      const from = new Date(url.searchParams.get('from'));
      const to = new Date(url.searchParams.get('to'));
      const paid = [...transfers.values()].filter((transfer) => transfer.state === 'COMPLETED');
      return answer(
        200,
        paid
          .filter(({ completedAt }) => new Date(completedAt) >= from && new Date(completedAt) < to)
          .map(({ id, amount, completedAt }) => ({ id, amount, completedAt })),
      );
    } else return answer(404, {});
    if (result) {
      console.log(new Date().toISOString(), request.method, id, result.state);
      answer(200, { state: result.state, reason: result.reason });
    }
  } catch (error) {
    console.log('error', error.message);
    answer(500, {});
  }
});
server.listen(Number(PORT), () => console.log('Other bank on port', PORT));
process.on('SIGTERM', () => process.exit(0));
