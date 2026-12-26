// @ts-check
/**
 * Links to the previous and next lesson, below the lesson. They follow the path of the user when
 * the lesson is in it, and otherwise the order of the overview.
 */

import { h, update } from '../core/dom.js';
import { t } from '../core/i18n.js';
import { currentLesson, lessonsInScope } from '../state.js';

/** @typedef {import('../core/store.js').Store<import('../state.js').AppState>} AppStore */
/** @typedef {import('../state.js').AppState} AppState */
/** @typedef {import('../domain/menu.js').MenuLesson} MenuLesson */

export class LessonStepsView {
  /** @param {{ store: AppStore, root: HTMLElement }} deps */
  constructor({ store, root }) {
    const render = () => update(root, ...links(store.state));
    store.watch((s) => s.menu, render);
    store.watch((s) => s.route.lessonName, render);
    store.watch((s) => s.tracks, render);
    store.watch((s) => s.trackId, render);
  }
}

/** @param {AppState} state */
function links(state) {
  const current = currentLesson(state);
  if (!current) return [];
  const scope = lessonsInScope(state);
  const lessons = scope.includes(current) ? scope : state.menu.flatMap((category) => category.lessons);
  const index = lessons.indexOf(current);
  return [
    step(lessons[index - 1], 'previous-lesson', t('lesson.previous'), 'bi-chevron-left'),
    step(lessons[index + 1], 'next-lesson', t('lesson.next'), 'bi-chevron-right'),
  ];
}

/**
 * @param {MenuLesson | undefined} lesson hidden when there is none
 * @param {string} id
 * @param {string} label
 * @param {string} icon
 */
function step(lesson, id, label, icon) {
  return h(
    'a',
    { id, class: 'wg-lesson-step', href: lesson?.route.hash ?? '#', hidden: !lesson },
    h('i', { class: `bi ${icon}`, 'aria-hidden': 'true' }),
    h('span', {}, h('span', { class: 'wg-lesson-step-label' }, label), ' ', h('span', {}, lesson?.title ?? ''))
  );
}
