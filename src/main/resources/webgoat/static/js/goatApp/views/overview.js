// @ts-check
/**
 * The overview of the lessons: a search box, filters on progress and the path switcher, and under
 * them the lessons per category, each with the progress on it. When the user follows a path, it
 * lists only the lessons of the path, numbered in its order; a search then also finds the others.
 *
 * Pointing at a lesson or category puts it in the store (`previewId`). The home page tells about it
 * in the bar above the overview, and the panel in a strip below it.
 */

import { h, mount } from '../core/dom.js';
import { t } from '../core/i18n.js';
import { LessonStatus, matchesQuery, titleMatches } from '../domain/menu.js';
import { trackLessons, trackTitle } from '../domain/track.js';
import { Route } from '../router.js';
import { currentLesson, currentTrack, lessonsInScope } from '../state.js';
import { categoryProgressText, lessonProgressText } from './progressText.js';

/** @typedef {import('../core/store.js').Store<import('../state.js').AppState>} AppStore */
/** @typedef {import('../state.js').AppState} AppState */
/** @typedef {import('../domain/menu.js').MenuCategory} MenuCategory */
/** @typedef {import('../domain/menu.js').MenuLesson} MenuLesson */
/** @typedef {import('../domain/menu.js').LessonStatusValue} LessonStatusValue */

/** Short, so the text does not flicker while the mouse passes over the list. */
const PREVIEW_DELAY_MS = 90;
const LEAVE_DELAY_MS = 150;

/** @typedef {LessonStatusValue | 'all'} Filter */

/** @type {readonly { filter: Filter, label: string }[]} */
const FILTERS = Object.freeze([
  { filter: 'all', label: 'overview.filter.all' },
  { filter: LessonStatus.BUSY, label: 'overview.filter.busy' },
  { filter: LessonStatus.NEW, label: 'overview.filter.new' },
  { filter: LessonStatus.SOLVED, label: 'overview.filter.solved' },
]);

export class OverviewView {
  #store;
  #onChooseTrack;
  #navigate;
  #search;
  #filters = h('div', { class: 'wg-overview-filters', role: 'group', 'aria-label': t('overview.filter') });
  #path = h('div', { class: 'wg-path' });
  #lessons;
  #detail = h('div', { class: 'wg-overview-detail', id: 'overview-detail' });
  /** @type {Filter} */
  #filter = 'all';
  #pathsOpen = false;
  /** Where the user clicked last. */
  #clicked = { x: -1, y: -1 };
  /** @type {ReturnType<typeof setTimeout> | undefined} */
  #timer;

  /**
   * @param {{
   *   store: AppStore,
   *   onChooseTrack: (id: string | null) => Promise<void>,
   *   navigate: (route: Route) => void,
   * }} deps
   */
  constructor({ store, onChooseTrack, navigate }) {
    this.#store = store;
    this.#onChooseTrack = onChooseTrack;
    this.#navigate = navigate;
    this.#search = h('input', {
      type: 'search',
      id: 'search',
      name: 'search',
      autocomplete: 'off',
      placeholder: t('searchmenu'),
      'aria-label': t('searchmenu'),
      'aria-controls': 'lesson-overview-lessons',
      'aria-keyshortcuts': '/',
      oninput: () => this.#renderLessons(),
      onkeydown: (/** @type {Event} */ event) => this.#searchKey(/** @type {KeyboardEvent} */ (event)),
    });
    this.#lessons = h(
      'div',
      {
        id: 'lesson-overview-lessons',
        onmouseleave: () => this.#preview(null, LEAVE_DELAY_MS),
        onfocusout: () => this.#preview(null, LEAVE_DELAY_MS),
      },
      h('div', { class: 'spinner-border spinner-border-sm text-secondary m-2', role: 'status' })
    );
    this.element = h(
      'div',
      { class: 'wg-overview', id: 'lesson-overview' },
      h(
        'div',
        { class: 'wg-overview-toolbar' },
        h('div', { class: 'wg-search', role: 'search' }, h('i', { class: 'bi bi-search', 'aria-hidden': 'true' }), this.#search),
        this.#filters,
        this.#path
      ),
      this.#lessons,
      this.#detail
    );

    const render = () => this.#render();
    store.watch((s) => s.menu, render);
    store.watch((s) => s.tracks, render);
    store.watch((s) => s.trackId, render);
    store.watch(
      (s) => s.route,
      () => {
        // A next visit starts with all lessons again.
        this.#search.value = '';
        this.#pathsOpen = false;
        this.#preview(null);
        render();
      }
    );
    store.watch((s) => s.previewId, () => this.#renderDetail());

    this.#path.addEventListener('keydown', (event) => {
      if (event.key !== 'Escape' || !this.#pathsOpen) return;
      // Only closes the list of paths, not the panel around it.
      event.preventDefault();
      this.#showPaths(false);
      document.getElementById('path-switcher')?.focus();
    });
    document.addEventListener('click', (event) => {
      this.#clicked = { x: event.clientX, y: event.clientY };
      if (this.#pathsOpen && !event.composedPath().includes(this.#path)) this.#showPaths(false);
    });
  }

  focusSearch() {
    this.#search.focus();
  }

  /**
   * @param {string | null} previewId
   * @param {number} [delay]
   */
  #preview(previewId, delay = 0) {
    clearTimeout(this.#timer);
    const show = () => {
      if (this.#store.state.previewId !== previewId) this.#store.set({ previewId });
    };
    if (delay > 0) this.#timer = setTimeout(show, delay);
    else show();
  }

  /**
   * Enter opens the best match, the down arrow goes to the first one, and Escape clears the search.
   *
   * @param {KeyboardEvent} event
   */
  #searchKey(event) {
    if (event.key === 'Enter') {
      event.preventDefault();
      const best = this.#bestMatch();
      if (best) this.#navigate(best.route);
    } else if (event.key === 'ArrowDown') {
      event.preventDefault();
      this.#lessons.querySelector('a')?.focus();
    } else if (event.key === 'Escape' && this.#search.value) {
      event.preventDefault();
      this.#search.value = '';
      this.#renderLessons();
    }
  }

  /** The lesson that Enter opens; undefined without a search or when nothing is found. */
  #bestMatch() {
    const query = this.#search.value;
    if (!query.trim()) return undefined;
    const found = this.#found();
    return found.find((lesson) => titleMatches(lesson, query)) ?? found[0];
  }

  /** The lessons on the screen, in order. */
  #found() {
    const { state } = this.#store;
    const inPath = lessonsInScope(state).filter((lesson) => this.#shows(lesson));
    return [...inPath, ...this.#outsidePath(state)];
  }

  /** @param {MenuLesson} lesson */
  #shows(lesson) {
    const category = this.#store.state.menu.find((c) => c.lessons.includes(lesson));
    return (
      (this.#filter === 'all' || lesson.status === this.#filter) &&
      category !== undefined &&
      matchesQuery(lesson, category, this.#search.value)
    );
  }

  /**
   * What a search finds outside the path of the user.
   *
   * @param {AppState} state
   */
  #outsidePath(state) {
    if (!currentTrack(state) || !this.#search.value.trim()) return [];
    const scope = lessonsInScope(state);
    return state.menu
      .flatMap((category) => category.lessons)
      .filter((lesson) => !scope.includes(lesson) && this.#shows(lesson));
  }

  #render() {
    if (this.#store.state.menu.length === 0) return;
    this.#renderFilters();
    this.#renderPath();
    this.#renderLessons();
  }

  #renderFilters() {
    const lessons = lessonsInScope(this.#store.state);
    this.#keepFocus(this.#filters, () =>
      mount(
        this.#filters,
        FILTERS.map(({ filter, label }) =>
          h(
            'button',
            {
              type: 'button',
              class: 'wg-overview-filter',
              id: `filter-${filter}`,
              'aria-pressed': String(filter === this.#filter),
              onclick: () => {
                this.#filter = filter;
                this.#renderFilters();
                this.#renderLessons();
              },
            },
            t(label),
            ' ',
            h(
              'span',
              { class: 'wg-overview-count' },
              filter === 'all' ? lessons.length : lessons.filter((lesson) => lesson.status === filter).length
            )
          )
        )
      )
    );
  }

  #renderLessons() {
    const { state } = this.#store;
    const track = currentTrack(state);
    const outside = this.#outsidePath(state);
    const lists = track
      ? [
          this.#steps(trackLessons(track, state.menu), trackTitle(track)),
          outside.length > 0 && h('h2', { class: 'wg-overview-outside' }, t('overview.outside.path')),
          outside.length > 0 && h('ul', { class: 'wg-overview-steps', id: 'outside-path' }, outside.map((l) => this.#lesson(l))),
        ]
      : [this.#categories(state.menu)];
    this.#keepFocus(this.#lessons, () =>
      mount(
        this.#lessons,
        ...lists,
        this.#found().length === 0 && h('p', { class: 'wg-overview-none', role: 'status' }, t('overview.none'))
      )
    );
    this.#renderDetail();
  }

  /** @param {readonly MenuCategory[]} menu */
  #categories(menu) {
    return h(
      'div',
      { class: 'wg-overview-categories' },
      menu.map((category) => {
        const shown = category.lessons.filter((lesson) => this.#shows(lesson));
        return shown.length > 0 && this.#category(category, shown);
      })
    );
  }

  /**
   * @param {MenuCategory} category
   * @param {readonly MenuLesson[]} shown
   */
  #category({ id, title, shortName, code, solved, lessons }, shown) {
    const complete = solved === lessons.length;
    return h(
      'section',
      { class: 'wg-overview-category' },
      h(
        'h2',
        {},
        h(
          'button',
          {
            type: 'button',
            id: `${id}-heading`,
            'aria-label': `${title}, ${solved} / ${lessons.length}`,
            // A tap on a touch screen, which has no hover.
            onclick: () => this.#preview(id),
            ...this.#previewOn(id),
          },
          code && h('span', { class: 'wg-overview-code' }, code),
          h('span', { class: 'wg-overview-name' }, shortName),
          h('span', { class: complete ? 'wg-overview-count complete' : 'wg-overview-count' }, `${solved}/${lessons.length}`)
        )
      ),
      h('div', { class: 'wg-overview-bar', style: `--wg-progress: ${(100 * solved) / lessons.length}%`, 'aria-hidden': 'true' }),
      h('ul', { id }, shown.map((lesson) => this.#lesson(lesson)))
    );
  }

  /**
   * @param {readonly MenuLesson[]} lessons
   * @param {string} label
   */
  #steps(lessons, label) {
    return h(
      'ol',
      { class: 'wg-overview-steps', id: 'path-lessons', 'aria-label': label },
      lessons.map((lesson, index) => this.#shows(lesson) && this.#lesson(lesson, index + 1))
    );
  }

  /**
   * @param {MenuLesson} lesson
   * @param {number} [step] number in the path
   */
  #lesson(lesson, step) {
    const { id, title, route, status, solved, total } = lesson;
    const current = route.lessonName === this.#store.state.route.lessonName;
    return h(
      'li',
      {},
      h(
        'a',
        {
          href: route.hash,
          id,
          class: `wg-overview-lesson ${status}`,
          'data-lesson': route.lessonName,
          'aria-current': current ? 'page' : null,
          'aria-describedby': `${id}-status`,
          ...this.#previewOn(id),
        },
        step && h('span', { class: 'wg-overview-step', 'aria-hidden': 'true' }, step),
        h('span', { class: 'wg-overview-title' }, title),
        status === LessonStatus.BUSY &&
          h('span', { class: 'wg-overview-busy wg-status-busy', 'aria-hidden': 'true' }, `${solved}/${total}`),
        status === LessonStatus.SOLVED && h('i', { class: 'bi bi-check-lg lesson-complete', 'aria-hidden': 'true' })
      ),
      h('span', { class: 'visually-hidden', id: `${id}-status` }, lessonProgressText(lesson))
    );
  }

  /** @param {string} id */
  #previewOn(id) {
    return {
      onmouseenter: (/** @type {Event} */ event) => {
        const { clientX, clientY } = /** @type {MouseEvent} */ (event);
        // The page changed under a mouse that did not move since the click: nobody points at this.
        if (clientX === this.#clicked.x && clientY === this.#clicked.y) return;
        this.#preview(id, PREVIEW_DELAY_MS);
      },
      onfocus: () => this.#preview(id),
    };
  }

  /** The strip under the lessons, shown in the panel: what the user points at, else the best match of the search, else the open lesson. */
  #renderDetail() {
    const { state } = this.#store;
    const category = state.menu.find((c) => c.id === state.previewId);
    if (category) {
      mount(this.#detail, detailText(category.title, category.description), h('span', {}, categoryProgressText(category)));
      return;
    }
    const lessons = state.menu.flatMap((c) => c.lessons);
    const lesson =
      lessons.find((l) => l.id === state.previewId) ??
      (this.#search.value.trim() ? this.#bestMatch() : currentLesson(state));
    if (!lesson) {
      mount(this.#detail);
      return;
    }
    mount(
      this.#detail,
      detailText(lesson.title, lesson.description),
      lesson.level && h('span', {}, lesson.level),
      lesson.topics.length > 0 && h('span', {}, lesson.topics.join(', ')),
      h('span', { class: `wg-status-${lesson.status}` }, lessonProgressText(lesson))
    );
  }

  /** @param {boolean} open */
  #showPaths(open) {
    this.#pathsOpen = open;
    this.#renderPath();
  }

  /** The button that names the path the user follows, with the list of paths under it. */
  #renderPath() {
    const { state } = this.#store;
    if (state.tracks.length === 0) return;
    const open = this.#pathsOpen;
    const current = currentTrack(state);
    /**
     * @param {string | null} id
     * @param {string} name
     * @param {readonly MenuLesson[]} lessons
     */
    const option = (id, name, lessons) => {
      const selected = (current?.id ?? null) === id;
      return h(
        'li',
        {},
        h(
          'button',
          {
            type: 'button',
            class: 'wg-path-option',
            id: `path-option-${id ?? 'all'}`,
            'aria-pressed': String(selected),
            onclick: () => {
              this.#filter = 'all';
              this.#showPaths(false);
              document.getElementById('path-switcher')?.focus();
              void this.#onChooseTrack(id);
            },
          },
          h('span', { class: 'wg-path-option-name' }, name),
          h('span', { class: 'wg-overview-count' }, `${lessons.filter((lesson) => lesson.complete).length}/${lessons.length}`),
          selected && h('i', { class: 'bi bi-check-lg', 'aria-hidden': 'true' })
        )
      );
    };
    this.#keepFocus(this.#path, () =>
      mount(
        this.#path,
        h(
          'button',
          {
            type: 'button',
            class: 'wg-path-switcher',
            id: 'path-switcher',
            'aria-expanded': String(open),
            'aria-controls': 'path-options',
            onclick: () => this.#showPaths(!open),
          },
          h('span', { class: 'wg-path-caption' }, t('menu.path')),
          ' ',
          h('span', { class: 'wg-path-name' }, current ? trackTitle(current) : t('menu.path.all')),
          h('i', { class: 'bi bi-chevron-down wg-switcher-chevron', 'aria-hidden': 'true' })
        ),
        h(
          'ul',
          { class: 'wg-path-options', id: 'path-options', hidden: !open, 'aria-label': t('menu.path.switch') },
          state.tracks.map((track) => option(track.id, trackTitle(track), trackLessons(track, state.menu))),
          option(null, t('menu.path.all'), state.menu.flatMap((category) => category.lessons)),
          h(
            'li',
            {},
            h(
              'a',
              { class: 'wg-path-option wg-path-guide', id: 'path-option-guide', href: Route.CHOOSE_PATH.hash },
              h('i', { class: 'bi bi-compass', 'aria-hidden': 'true' }),
              h('span', { class: 'wg-path-option-name' }, t('menu.path.guide'))
            )
          )
        )
      )
    );
  }

  /**
   * Rendering replaces the elements; keep keyboard users where they were.
   *
   * @param {HTMLElement} root
   * @param {() => void} render
   */
  #keepFocus(root, render) {
    const focused = root.contains(document.activeElement) ? document.activeElement?.id : undefined;
    render();
    if (focused) document.getElementById(focused)?.focus();
  }
}

/**
 * @param {string} title
 * @param {string} description
 */
function detailText(title, description) {
  return h('div', { class: 'wg-overview-detail-text' }, h('strong', {}, title), description && h('span', {}, description));
}
