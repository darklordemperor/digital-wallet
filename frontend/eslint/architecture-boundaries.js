// @ts-check
/**
 * Local ESLint rule: layer boundaries of src/app (the frontend counterpart of the backend ArchitectureTest).
 * See docs/frontend-architecture.md.
 *
 *   root (app.*, injection.ts) -> anything
 *   layout        -> core, shared, layout, domain
 *   features/<x>  -> core, shared, domain, features/<x>   (never another feature, never data)
 *   shared        -> core, shared, domain
 *   core          -> core, domain
 *   data          -> data, domain, core                   (repository implementations, DTO mappers)
 *   domain        -> domain                               (entities, repository interfaces, use cases)
 *
 * Plus:
 * - `core/api` (HTTP adapters) may be imported only by `data/`, `core`, the composition root and spec files.
 * - `core/models` (DTOs) stays out of UI code (features, shared, layout): screens use domain entities. The
 *   `auth` feature is the exception, because sign-in and the session are core infrastructure.
 * - `domain/` may not import Angular packages: entities and use cases are plain TypeScript (rxjs is allowed).
 *
 * Relative imports are resolved to the file they point at before the check, so `../transfer/...` from
 * features/dashboard is caught even though the path never says "features".
 */
const path = require('node:path');

const APP_SEGMENT = '/src/app/';

/**
 * @typedef {{
 *   layer: 'root' | 'core' | 'shared' | 'layout' | 'features' | 'domain' | 'data',
 *   feature?: string,
 *   coreArea?: string,
 * }} Location
 */

/**
 * @param {string} file absolute path, any separator
 * @returns {Location | null} null when the file is outside src/app
 */
function locate(file) {
  const normalized = file.split(path.sep).join('/');
  const index = normalized.lastIndexOf(APP_SEGMENT);
  if (index < 0) {
    return null;
  }
  const parts = normalized.slice(index + APP_SEGMENT.length).split('/');
  if (parts.length === 1) {
    return { layer: 'root' };
  }
  const [top, second] = parts;
  if (top === 'features') {
    return { layer: 'features', feature: second };
  }
  if (top === 'core') {
    return { layer: 'core', coreArea: second };
  }
  if (top === 'shared' || top === 'layout') {
    return { layer: top };
  }
  if (top === 'domain' || top === 'data') {
    return { layer: top };
  }
  return { layer: 'root' };
}

/** @param {Location} location */
function describe(location) {
  return location.layer === 'features' ? `features/${location.feature}` : location.layer;
}

/** @type {Record<string, string[]>} */
const ALLOWED = {
  layout: ['core', 'shared', 'layout', 'domain'],
  shared: ['core', 'shared', 'domain'],
  core: ['core', 'domain'],
  data: ['data', 'domain', 'core'],
  domain: ['domain'],
};

/**
 * @param {Location} from
 * @param {Location} to
 */
function isAllowed(from, to) {
  if (from.layer === 'root') {
    return true;
  }
  if (from.layer === 'features') {
    return (
      to.layer === 'core' ||
      to.layer === 'shared' ||
      to.layer === 'domain' ||
      (to.layer === 'features' && to.feature === from.feature)
    );
  }
  return (ALLOWED[from.layer] ?? []).includes(to.layer);
}

/**
 * True when `from` may not reach the HTTP adapters in core/api (it must go through a use case).
 *
 * @param {Location} from
 * @param {Location} to
 * @param {boolean} isSpec
 */
function bypassesFacade(from, to, isSpec) {
  return (
    to.layer === 'core' &&
    to.coreArea === 'api' &&
    from.layer !== 'core' &&
    from.layer !== 'root' &&
    from.layer !== 'data' &&
    !isSpec
  );
}

/**
 * True when UI code reaches the transport DTOs in core/models instead of domain entities.
 *
 * @param {Location} from
 * @param {Location} to
 * @param {boolean} isSpec
 */
function usesDto(from, to, isSpec) {
  const ui = from.layer === 'features' || from.layer === 'shared' || from.layer === 'layout';
  return (
    ui &&
    !isSpec &&
    !(from.layer === 'features' && from.feature === 'auth') &&
    to.layer === 'core' &&
    to.coreArea === 'models'
  );
}

/** @param {Location} from */
function allowedFor(from) {
  if (from.layer === 'features') {
    return `core, shared, domain, features/${from.feature}`;
  }
  return (ALLOWED[from.layer] ?? ['anything']).join(', ');
}

/** @type {import('eslint').Rule.RuleModule} */
const boundaries = {
  meta: {
    type: 'problem',
    docs: { description: 'Enforce the src/app layer boundaries (docs/frontend-architecture.md).' },
    schema: [],
    messages: {
      forbidden:
        "'{{from}}' must not import from '{{to}}' (allowed: {{allowed}}). See docs/frontend-architecture.md.",
      apiOutsideData:
        "'{{from}}' must not import core/api: call a use case (or the feature facade). " +
        'See docs/frontend-architecture.md.',
      dtoOutsideData:
        "'{{from}}' must not import core/models (DTOs): use the domain entities. " +
        'See docs/frontend-architecture.md.',
      domainFramework:
        "domain must stay plain TypeScript: do not import '{{pkg}}'. See docs/frontend-architecture.md.",
    },
  },
  create(context) {
    const located = locate(context.filename);
    if (!located || located.layer === 'root') {
      return {};
    }
    const from = located;
    const isSpec = context.filename.endsWith('.spec.ts');

    /** @param {import('estree').Node & { source?: unknown }} node */
    function check(node) {
      const source =
        /** @type {(import('estree').Node & { value?: unknown }) | null | undefined} */ (
          node.source
        );
      if (!source || source.type !== 'Literal' || typeof source.value !== 'string') {
        return;
      }
      if (!source.value.startsWith('.')) {
        if (from.layer === 'domain' && !isSpec && source.value.startsWith('@angular/')) {
          context.report({
            node: source,
            messageId: 'domainFramework',
            data: { pkg: source.value },
          });
        }
        return;
      }
      const to = locate(path.resolve(path.dirname(context.filename), source.value));
      if (!to) {
        return;
      }
      const data = { from: describe(from), to: describe(to), allowed: allowedFor(from) };
      if (!isAllowed(from, to)) {
        context.report({ node: source, messageId: 'forbidden', data });
      } else if (bypassesFacade(from, to, isSpec)) {
        context.report({ node: source, messageId: 'apiOutsideData', data });
      } else if (usesDto(from, to, isSpec)) {
        context.report({ node: source, messageId: 'dtoOutsideData', data });
      }
    }

    return {
      ImportDeclaration: check,
      ExportNamedDeclaration: check,
      ExportAllDeclaration: check,
      ImportExpression: check,
    };
  },
};

module.exports = {
  meta: { name: 'architecture' },
  rules: { boundaries },
  // Exported for the rule's own unit check.
  _internal: { locate, isAllowed, bypassesFacade, usesDto },
};
