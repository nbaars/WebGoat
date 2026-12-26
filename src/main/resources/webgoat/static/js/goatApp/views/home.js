// @ts-check
/**
 * The bar above the overview on the home page. It offers to continue with the last lesson, or with
 * the next one that is not solved. While the user points at a lesson or category in the overview,
 * it tells what that is about.
 */

import { h, mount } from '../core/dom.js';
import { t } from '../core/i18n.js';
import { trackTitle } from '../domain/track.js';
import { currentTrack, lessonsInScope } from '../state.js';
import { categoryLabel, categoryProgressText, lessonProgressText } from './progressText.js';

/** @typedef {import('../core/store.js').Store<import('../state.js').AppState>} AppStore */
/** @typedef {import('../state.js').AppState} AppState */
/** @typedef {import('../domain/menu.js').MenuCategory} MenuCategory */
/** @typedef {import('../domain/menu.js').MenuLesson} MenuLesson */
/** @typedef {import('../router.js').Route} Route */

export class HomeView {
  /** @param {{ store: AppStore, root: HTMLElement }} deps */
  constructor({ store, root }) {
    const render = () => {
      const { state } = store;
      if (state.menu.length === 0) return;
      const category = state.menu.find((c) => c.id === state.previewId);
      const lesson = category ? undefined : state.menu.flatMap((c) => c.lessons).find((l) => l.id === state.previewId);
      if (category) mount(root, ...categoryPreview(category));
      else if (lesson) mount(root, ...lessonPreview(lesson, state));
      else mount(root, ...resume(state));
    };
    store.watch((s) => s.menu, render);
    store.watch((s) => s.previewId, render);
    store.watch((s) => s.lastLesson, render);
    store.watch((s) => s.tracks, render);
    store.watch((s) => s.trackId, render);
  }
}

/** @param {MenuCategory} category */
function categoryPreview(category) {
  const lead = category.code ? `${t('menu.group.owasp')}, ${category.code}` : t('overview.category');
  return [
    main(lead, category.name, category.description),
    h('div', { class: 'wg-home-facts' }, h('strong', {}, categoryProgressText(category))),
  ];
}

/**
 * @param {MenuLesson} lesson
 * @param {AppState} state
 */
function lessonPreview(lesson, state) {
  const category = state.menu.find((c) => c.lessons.includes(lesson));
  return [
    main(category ? categoryLabel(category) : '', lesson.title, lesson.description),
    h(
      'div',
      { class: 'wg-home-facts' },
      h('strong', { class: `wg-status-${lesson.status}` }, lessonProgressText(lesson)),
      lesson.level && h('span', {}, lesson.level),
      lesson.topics.length > 0 && h('span', {}, lesson.topics.join(', '))
    ),
  ];
}

/** @param {AppState} state */
function resume(state) {
  const scope = lessonsInScope(state);
  const track = currentTrack(state);
  const next = nextLesson(state, scope);
  const solved = scope.filter((lesson) => lesson.complete).length;
  const assignments = scope.reduce((sum, lesson) => sum + lesson.total, 0);
  const assignmentsSolved = scope.reduce((sum, lesson) => sum + lesson.solved, 0);
  const category = next && state.menu.find((c) => c.lessons.includes(next.lesson));
  return [
    next
      ? main(
          t(next.started ? 'home.continue.lead' : 'home.next.lead'),
          next.lesson.title,
          [category?.name, lessonProgressText(next.lesson)].filter(Boolean).join(', ')
        )
      : main(track ? trackTitle(track) : t('menu.path.all'), t('home.done'), t('home.done.text')),
    h(
      'div',
      { class: 'wg-home-totals' },
      total('overall-progress', solved, scope.length, t('home.lessons.solved')),
      total('overall-assignments', assignmentsSolved, assignments, t('home.assignments.solved'))
    ),
    next &&
      h(
        'a',
        { class: 'wg-button-primary', id: 'home-continue', href: next.route.hash },
        t(next.started ? 'home.continue' : 'home.start'),
        h('i', { class: 'bi bi-arrow-right', 'aria-hidden': 'true' })
      ),
  ];
}

/**
 * The last lesson while it is not solved, at the page that was open. After that the next lesson
 * that is not solved, from the start again after the last one; none when all are solved.
 *
 * @param {AppState} state
 * @param {readonly MenuLesson[]} scope
 * @returns {{ lesson: MenuLesson, route: Route, started: boolean } | undefined}
 */
function nextLesson({ lastLesson }, scope) {
  const last = scope.findIndex((lesson) => lesson.route.lessonName === lastLesson?.lessonName);
  if (lastLesson && last >= 0 && !scope[last].complete) {
    return { lesson: scope[last], route: lastLesson, started: true };
  }
  const lesson = [...scope.slice(last + 1), ...scope.slice(0, last + 1)].find((candidate) => !candidate.complete);
  return lesson && { lesson, route: lesson.route, started: lesson.solved > 0 };
}

/**
 * @param {string} lead
 * @param {string} title
 * @param {string} text
 */
function main(lead, title, text) {
  return h(
    'div',
    { class: 'wg-home-main' },
    h('p', { class: 'wg-home-lead' }, lead),
    h('h1', { class: 'wg-home-title', id: 'home-title' }, title),
    text && h('p', { class: 'wg-home-text' }, text)
  );
}

/**
 * @param {string} id
 * @param {number} solved
 * @param {number} all
 * @param {string} label
 */
function total(id, solved, all, label) {
  return h(
    'div',
    {},
    h('div', { class: 'wg-home-number', id }, String(solved), h('span', {}, ` / ${all}`)),
    h('div', { class: 'wg-home-label' }, label)
  );
}
