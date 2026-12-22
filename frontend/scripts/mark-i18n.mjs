// One-off helper (kept for future templates): adds stable i18n IDs to static text and to literal
// placeholder / aria-label / title attributes in inline component templates.
//   node scripts/mark-i18n.mjs src/app/features/x/x.component.ts ...
// Text mixed with {{ interpolation }} is left alone and reported, to be marked by hand.
import { readFileSync, writeFileSync } from 'node:fs';
import { basename } from 'node:path';

const VOID = new Set([
  'input',
  'img',
  'br',
  'hr',
  'meta',
  'link',
  'source',
  'path',
  'circle',
  'rect',
  'line',
]);
const skipped = [];

function slug(text) {
  const words = text
    .toLowerCase()
    .replace(/&[a-z]+;/g, ' ')
    .match(/[a-z0-9]+/g) ?? ['text'];
  return words.slice(0, 6).join('-');
}

function tokenize(t) {
  const tokens = [];
  let i = 0;
  while (i < t.length) {
    if (t[i] === '<' && /[a-zA-Z/!]/.test(t[i + 1] ?? '')) {
      let j = i + 1;
      let quote = null;
      for (; j < t.length; j++) {
        const c = t[j];
        if (quote) {
          if (c === quote) quote = null;
        } else if (c === '"' || c === "'") quote = c;
        else if (c === '>') break;
      }
      tokens.push({ type: 'tag', value: t.slice(i, j + 1) });
      i = j + 1;
    } else {
      let j = i;
      while (j < t.length && !(t[j] === '<' && /[a-zA-Z/!]/.test(t[j + 1] ?? ''))) j++;
      tokens.push({ type: 'text', value: t.slice(i, j) });
      i = j;
    }
  }
  return tokens;
}

const tagName = (tag) => (tag.match(/^<\/?\s*([a-zA-Z][\w-]*)/) ?? [])[1]?.toLowerCase();
const isOpening = (tag) =>
  !tag.startsWith('</') && !tag.startsWith('<!') && !tag.endsWith('/>') && !VOID.has(tagName(tag));
const translatable = (s) => /[A-Za-z]{2}/.test(s) && !/^[A-Z0-9 _\-/.:•·×+%#&;()]+$/.test(s.trim());

function markTemplate(template, prefix, file) {
  const tokens = tokenize(template);
  const used = new Map();
  const id = (text) => {
    const base = `${prefix}.${slug(text)}`;
    const key = text.trim().replace(/\s+/g, ' ');
    if (!used.has(base)) used.set(base, key);
    if (used.get(base) === key) return base;
    let n = 2;
    while (used.has(`${base}-${n}`) && used.get(`${base}-${n}`) !== key) n++;
    used.set(`${base}-${n}`, key);
    return `${base}-${n}`;
  };
  for (let k = 0; k < tokens.length; k++) {
    const tok = tokens[k];
    if (tok.type === 'tag') {
      tok.value = tok.value.replace(
        /(\s)(placeholder|aria-label|title)="([^"{}]*)"/g,
        (m, sp, attr, val) =>
          tok.value.includes(`i18n-${attr}`) || !translatable(val)
            ? m
            : `${sp}${attr}="${val}" i18n-${attr}="@@${id(val)}"`,
      );
      continue;
    }
    const text = tok.value;
    if (!translatable(text)) continue;
    if (text.includes('{{')) {
      skipped.push(`${file}: ${text.trim().replace(/\s+/g, ' ').slice(0, 80)}`);
      continue;
    }
    const prev = tokens[k - 1];
    const next = tokens[k + 1];
    if (prev?.type === 'tag' && /\si18n(=|\s|>)/.test(prev.value)) continue;
    const pure = !/[{}]|@[a-z]+/.test(text);
    if (
      pure &&
      prev?.type === 'tag' &&
      isOpening(prev.value) &&
      next?.type === 'tag' &&
      next.value.startsWith('</') &&
      tagName(next.value) === tagName(prev.value)
    ) {
      prev.value = `${prev.value.slice(0, -1).trimEnd()} i18n="@@${id(text)}">`;
      continue;
    }
    // Text among siblings or control flow: wrap each plain-text piece.
    tok.value = text.replace(/(?<!@)\b[^{}@\n][^{}@]*/g, (run, offset) => {
      // An @ that does not start a control-flow block (an email address) ends the run without a match.
      if (/^@(?![a-z])/.test(text.slice(offset + run.length))) return run;
      const piece = run.trimEnd();
      const trail = run.slice(piece.length);
      if (!translatable(piece) || /^\s*\(/.test(piece) || /[()=;]/.test(piece)) return run;
      const core = piece.trimStart();
      const lead = piece.slice(0, piece.length - core.length);
      return `${lead}<ng-container i18n="@@${id(core)}">${core}</ng-container>${trail}`;
    });
  }
  return tokens.map((t) => t.value).join('');
}

for (const file of process.argv.slice(2)) {
  const src = readFileSync(file, 'utf8');
  const prefix = basename(file)
    .replace(/\.component\.ts$/, '')
    .replace(/\.ts$/, '');
  const out = src.replace(
    /(template:\s*`)([\s\S]*?)(`,\r?\n)/,
    (m, a, t, b) => a + markTemplate(t, prefix, file) + b,
  );
  if (out !== src) writeFileSync(file, out);
}
if (skipped.length) {
  console.log(`Left for manual marking (${skipped.length}):`);
  for (const s of skipped) console.log('  ' + s);
}
