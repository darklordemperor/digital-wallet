// Fails unless every alert rule has a section in the runbook and every section still has its rule.
import { globSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const root = new URL('..', import.meta.url);
const read = (path) => readFileSync(new URL(path, root), 'utf8');
const all = (text, pattern) => new Set([...text.matchAll(pattern)].map((match) => match[1]));

const ruleFiles = globSync('infra/prometheus/*/*.rules.yml', { cwd: fileURLToPath(root) }).map((path) =>
  path.replaceAll('\\', '/'),
);
const rules = all(
  ['infra/prometheus/alerts.yml', ...ruleFiles].map(read).join('\n'),
  /^\s*- alert: (\w+)/gm,
);
const sections = all(read('docs/observability/runbook.md'), /^### (\w+)/gm);
const missing = [...rules].filter((name) => !sections.has(name));
const stale = [...sections].filter((name) => !rules.has(name));

if (rules.size === 0 || missing.length || stale.length) {
  console.error('Alerts without a section:', missing, 'sections without an alert:', stale);
  process.exit(1);
}
console.log(`Runbook covers all ${rules.size} alerts.`);
