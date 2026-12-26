// @ts-check
/**
 * The button in the top bar that names the current lesson with its progress, and opens the
 * overview as a panel over the page. The overview exists once: it is part of the home page there,
 * and moves to the panel on every other page.
 *
 * The / key goes to the search box of the overview from every page.
 */

import { h, mount } from '../core/dom.js';
import { t } from '../core/i18n.js';
import { RouteKind } from '../router.js';
import { currentCategory, currentLesson } from '../state.js';

/** @typedef {import('../core/store.js').Store<import('../state.js').AppState>} AppStore */
/** @typedef {import('../state.js').AppState} AppState */
/** @typedef {import('./overview.js').OverviewView} OverviewView */

/**
 * @typedef {object} SwitcherElements
 * @property {HTMLElement} button `#lesson-switcher`
 * @property {HTMLElement} panel  `#lesson-overview-panel`
 * @property {HTMLElement} home   holds the overview on the home page
 */

export class LessonSwitcherView {
  /** @param {{ store: AppStore, overview: OverviewView, elements: SwitcherElements }} deps */
  constructor({ store, overview, elements }) {
    const { button, panel, home } = elements;
    const close = () => store.state.overviewOpen && store.set({ overviewOpen: false, previewId: null });
    const open = () => {
      store.set({ overviewOpen: true, previewId: null });
      // On a phone the keyboard would cover the lessons.
      if (HAS_MOUSE.matches) overview.focusSearch();
    };

    const render = () => renderButton(button, store.state);
    store.watch((s) => s.menu, render);
    store.watch(
      (s) => s.route,
      ({ kind }) => {
        close();
        const place = kind === RouteKind.OVERVIEW ? home : panel;
        if (overview.element.parentElement !== place) place.append(overview.element);
        button.hidden = kind === RouteKind.OVERVIEW || kind === RouteKind.CHOOSE_PATH;
        render();
      }
    );
    store.watch(
      (s) => s.overviewOpen,
      (isOpen) => {
        panel.hidden = !isOpen;
        button.setAttribute('aria-expanded', String(isOpen));
      }
    );

    button.addEventListener('click', () => (store.state.overviewOpen ? close() : open()));
    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && store.state.overviewOpen && !event.defaultPrevented) {
        close();
        button.focus();
      }
      if (event.key === '/' && !event.ctrlKey && !event.metaKey && !event.altKey && !isTyping(event.target)) {
        const { kind } = store.state.route;
        if (kind === RouteKind.CHOOSE_PATH) return;
        event.preventDefault();
        if (kind === RouteKind.OVERVIEW) overview.focusSearch();
        else open();
      }
    });
    // composedPath, because a click can replace the element that was clicked.
    document.addEventListener('click', (event) => {
      const path = event.composedPath();
      if (!path.includes(panel) && !path.includes(button)) close();
    });
    // A click on the lesson that is already open does not change the route.
    panel.addEventListener('click', (event) => {
      if (event.target instanceof Element && event.target.closest('a')) close();
    });
  }
}

const HAS_MOUSE = window.matchMedia('(hover: hover)');

/**
 * @param {HTMLElement} button
 * @param {AppState} state
 */
function renderButton(button, state) {
  if (state.menu.length === 0) return;
  const lesson = currentLesson(state);
  const code = currentCategory(state)?.code;
  const progress = lesson && (lesson.complete ? t('overview.solved') : `${lesson.solved}/${lesson.total}`);
  const chevron = h('i', { class: 'bi bi-chevron-down wg-switcher-chevron', 'aria-hidden': 'true' });
  if (!lesson) {
    mount(button, h('span', { class: 'wg-switcher-title' }, t('overview.all')), chevron);
    return;
  }
  mount(
    button,
    code && h('span', { class: 'wg-switcher-code' }, code),
    h('span', { class: 'wg-switcher-title' }, lesson.title),
    h('span', { class: `wg-switcher-progress wg-status-${lesson.status}` }, progress),
    chevron
  );
}

/**
 * Typing in a field, including the code editors in some lessons, never opens the overview.
 *
 * @param {EventTarget | null} target
 */
function isTyping(target) {
  return (
    target instanceof Element &&
    target.closest('input, textarea, select, [contenteditable]:not([contenteditable="false"]), .ace_editor') !== null
  );
}
