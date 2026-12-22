// Builds src/locale/messages.th.xlf from the extracted messages.xlf and the Thai dictionary th.json.
// Fails (exit 1) on a message without a Thai translation, or on a stale entry in th.json, so a new
// i18n marker cannot ship untranslated. Run through `npm run i18n:th` (extracts first).
import { readFileSync, writeFileSync } from 'node:fs';

const source = readFileSync('src/locale/messages.xlf', 'utf8');
const dictionary = JSON.parse(readFileSync('src/locale/th.json', 'utf8'));
const escape = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

const ids = new Set();
const missing = [];
const output = source
  .replace('source-language="en-US"', 'source-language="en-US" target-language="th"')
  .replace(/<trans-unit id="([^"]+)"([^>]*)>([\s\S]*?)<\/source>/g, (unit, id, attrs, body) => {
    ids.add(id);
    const thai = dictionary[id];
    if (thai === undefined) {
      missing.push(id);
      return unit;
    }
    // {INTERPOLATION}, {ICU}, {START_TAG_SPAN}… in th.json stand for the source's <x id="…"/> placeholders.
    const placeholders = Object.fromEntries(
      [...body.matchAll(/<x id="([^"]+)"[^>]*\/>/g)].map((m) => [m[1], m[0]]),
    );
    const target = escape(thai).replace(
      /\{([A-Za-z][A-Za-z0-9_]*)\}/g,
      (token, name) => placeholders[name] ?? token,
    );
    return `<trans-unit id="${id}"${attrs}>${body}</source>\n        <target state="translated">${target}</target>`;
  });

const stale = Object.keys(dictionary).filter((id) => !ids.has(id));
if (missing.length || stale.length) {
  if (missing.length) console.error(`Missing Thai translations: ${missing.join(', ')}`);
  if (stale.length) console.error(`Entries in th.json no longer used: ${stale.join(', ')}`);
  process.exit(1);
}
writeFileSync('src/locale/messages.th.xlf', output);
console.log(`messages.th.xlf: ${ids.size} messages translated`);
