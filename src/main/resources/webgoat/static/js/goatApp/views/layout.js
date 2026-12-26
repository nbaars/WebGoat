// @ts-check
/**
 * Page chrome: which top-level page is visible, and the lesson buttons.
 */

import { setVisible } from '../core/dom.js';
import { RouteKind } from '../router.js';

/** @typedef {import('../core/store.js').Store<import('../state.js').AppState>} AppStore */
/** @typedef {import('../router.js').RouteKindValue} RouteKindValue */

/**
 * Which `section.pages` element each route shows.
 *
 * @type {Readonly<Record<RouteKindValue, string | null>>}
 */
const PAGE_FOR_ROUTE = Object.freeze({
  [RouteKind.NONE]: null,
  [RouteKind.LESSON]: 'lesson-page',
  [RouteKind.TEST]: 'lesson-page',
  [RouteKind.REPORT_CARD]: 'report-card-page',
  [RouteKind.ADMIN_PANEL]: 'admin-panel-page',
  [RouteKind.CHOOSE_PATH]: 'choose-path-page',
  [RouteKind.OVERVIEW]: 'overview-page',
});

/**
 * @typedef {object} LayoutElements
 * @property {HTMLElement} shell        `.wg-shell`
 * @property {HTMLElement} helpControls `#help-controls`
 */

export class LayoutView {
  /** @param {{ store: AppStore, elements: LayoutElements }} deps */
  constructor({ store, elements }) {
    const { shell, helpControls } = elements;
    store.watch(
      (s) => s.route,
      ({ kind }) => {
        showPage(PAGE_FOR_ROUTE[kind]);
        setVisible(helpControls, kind === RouteKind.LESSON);
        // These pages have a heading of their own.
        shell.classList.toggle('wg-own-heading', kind === RouteKind.CHOOSE_PATH || kind === RouteKind.OVERVIEW);
      }
    );
  }
}

/** @param {string | null} id */
function showPage(id) {
  if (!id) return;
  for (const page of document.querySelectorAll('.pages')) {
    /** @type {HTMLElement} */ (page).style.display = page.id === id ? '' : 'none';
  }
}
