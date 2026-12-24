// Stands in for the chat or paging service that a real team would use. Keeps the last messages in memory.
//   POST /alerts        Alertmanager's webhook; ?page=true marks what would wake somebody up
//   GET  /              the messages as a page, newest first
//   GET  /messages      the same as JSON
import { createServer } from 'node:http';

const RUNBOOK = 'docs/observability/runbook.md';
const MAX_MESSAGES = 200;
const MAX_BODY = 1_000_000;
const messages = [];

const escapeHtml = (text) =>
  String(text).replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);

function store(notification, paged) {
  const message = {
    receivedAt: new Date().toISOString(),
    status: notification.status,
    paged,
    alerts: (notification.alerts ?? []).map((alert) => ({
      name: alert.labels.alertname,
      severity: alert.labels.severity,
      status: alert.status,
      summary: alert.annotations.summary,
      startsAt: alert.startsAt,
      runbook: `${RUNBOOK}#${alert.labels.alertname.toLowerCase()}`,
    })),
  };
  messages.unshift(message);
  messages.length = Math.min(messages.length, MAX_MESSAGES);
  console.log(JSON.stringify(message));
}

const page = () => `<!doctype html><html lang="en"><meta charset="utf-8"><meta http-equiv="refresh" content="10">
<title>Alert inbox</title><style>body{font:16px system-ui;margin:2rem;max-width:60rem}li{margin:.75rem 0}</style>
<h1>Alert inbox</h1>${messages.length ? '' : '<p>No messages yet.</p>'}<ul>${messages
  .map(
    (m) => `<li><strong>${escapeHtml(m.status.toUpperCase())}${m.paged ? ' (page)' : ''}</strong> ${escapeHtml(m.receivedAt)}
<ul>${m.alerts.map((a) => `<li>${escapeHtml(a.name)}: ${escapeHtml(a.summary)} <code>${escapeHtml(a.runbook)}</code></li>`).join('')}</ul></li>`,
  )
  .join('')}</ul></html>`;

createServer((request, response) => {
  const url = new URL(request.url, 'http://inbox');
  if (request.method === 'POST' && url.pathname === '/alerts') {
    let body = '';
    request.on('data', (chunk) => {
      body += chunk;
      if (body.length > MAX_BODY) request.destroy();
    });
    request.on('end', () => {
      try {
        store(JSON.parse(body), url.searchParams.get('page') === 'true');
        response.writeHead(204).end();
      } catch {
        // 4xx: Alertmanager does not send it again.
        response.writeHead(400).end();
      }
    });
  } else if (request.method === 'GET' && url.pathname === '/messages') {
    response.writeHead(200, { 'Content-Type': 'application/json' }).end(JSON.stringify(messages));
  } else if (request.method === 'GET' && url.pathname === '/') {
    response.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' }).end(page());
  } else {
    response.writeHead(404).end();
  }
}).listen(9099);

process.on('SIGTERM', () => process.exit(0));
