// Turns {{ cond ? 'Text A' : 'Text B' }} in inline templates into @if blocks with translatable text.
import { readFileSync, writeFileSync } from 'node:fs';
import { basename } from 'node:path';
const slug = (t) => (t.toLowerCase().match(/[a-z0-9]+/g) ?? ['text']).slice(0, 6).join('-');
let count = 0;
for (const file of process.argv.slice(2)) {
  const src = readFileSync(file, 'utf8');
  const prefix = basename(file).replace(/\.component\.ts$/, '');
  const out = src.replace(
    /(template:\s*`)([\s\S]*?)(`,\r?\n)/,
    (m, a, t, b) =>
      a +
      t.replace(
        /\{\{([^{}?'"]+)\?\s*'([^'{}]*)'\s*:\s*'([^'{}]*)'\s*\}\}/g,
        (all, cond, yes, no) => {
          if (!cond.trim() || !/[A-Za-z]/.test(yes) || !/[A-Za-z]/.test(no)) return all;
          count++;
          return `@if (${cond.trim()}) {<ng-container i18n="@@${prefix}.${slug(yes)}">${yes}</ng-container>} @else {<ng-container i18n="@@${prefix}.${slug(no)}">${no}</ng-container>}`;
        },
      ) +
      b,
  );
  if (out !== src) writeFileSync(file, out);
}
console.log(`${count} ternaries converted`);
