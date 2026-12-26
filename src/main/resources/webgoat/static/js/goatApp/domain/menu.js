// @ts-check
/**
 * The lesson menu: categories with their lessons, as shown in the overview.
 */

import { Route } from '../router.js';

/** @typedef {import('../core/api.js').MenuItemDto} MenuItemDto */

const OWASP_KEY = /^category\.(a\d+)$/;

/**
 * DOM id derived from a translated name.
 *
 * @param {string} name
 */
export function menuId(name) {
  return name.replace(/[\s()!:;@#$%^&*]/g, '');
}

/** How far the user is with a lesson; the overview filters on it. */
export const LessonStatus = Object.freeze({
  NEW: 'new',
  BUSY: 'busy',
  SOLVED: 'solved',
});

/** @typedef {typeof LessonStatus[keyof typeof LessonStatus]} LessonStatusValue */

/**
 * Looks up labels. `optional` gives an empty text, or the fallback, for a key without a label.
 *
 * @typedef {object} Labels
 * @property {(key: string) => string} t
 * @property {(key: string, fallback?: string) => string} optional
 */

export class MenuLesson {
  /**
   * @param {object} fields
   * @param {string} fields.id
   * @param {string} fields.title translated title
   * @param {string} fields.description one or two sentences; empty when the lesson has none
   * @param {Route} fields.route
   * @param {boolean} fields.complete
   * @param {number} fields.solved number of solved assignments
   * @param {number} fields.total number of assignments
   * @param {string} fields.level translated level, or empty
   * @param {readonly string[]} fields.topics translated topics
   */
  constructor({ id, title, description, route, complete, solved, total, level, topics }) {
    this.id = id;
    this.title = title;
    this.description = description;
    this.route = route;
    this.complete = complete;
    this.solved = solved;
    this.total = total;
    this.level = level;
    this.topics = topics;
    Object.freeze(this);
  }

  /** @returns {LessonStatusValue} */
  get status() {
    if (this.complete) return LessonStatus.SOLVED;
    return this.solved > 0 ? LessonStatus.BUSY : LessonStatus.NEW;
  }
}

export class MenuCategory {
  /**
   * @param {object} fields
   * @param {string} fields.id
   * @param {string} fields.title translated title, e.g. `(A7) Authentication Failures`
   * @param {string} fields.shortName name that fits in a column of the overview
   * @param {string} fields.description
   * @param {string} fields.code OWASP code, e.g. `A7`; empty for the other categories
   * @param {readonly MenuLesson[]} fields.lessons
   */
  constructor({ id, title, shortName, description, code, lessons }) {
    this.id = id;
    this.title = title;
    this.shortName = shortName;
    this.description = description;
    this.code = code;
    this.lessons = lessons;
    Object.freeze(this);
  }

  /** The title without its `(A7)` prefix; the shell shows the code separately. */
  get name() {
    return nameOf(this.title, this.code);
  }

  /** Number of solved lessons. */
  get solved() {
    return this.lessons.filter((lesson) => lesson.complete).length;
  }

  /**
   * @param {MenuItemDto} dto
   * @param {Labels} labels
   */
  static fromDto(dto, { t, optional }) {
    const title = t(dto.name);
    const id = menuId(title);
    const lessons = (dto.children ?? []).map((child) => {
      const lessonTitle = t(child.name);
      const route = Route.parse(child.link ?? '');
      return new MenuLesson({
        id: `${id}-${menuId(lessonTitle)}`,
        title: lessonTitle,
        description: optional(`lesson.description.${route.lessonName}`),
        route,
        complete: child.complete,
        solved: child.assignmentsSolved,
        total: child.assignments,
        level: child.level ? t(child.level) : '',
        topics: Object.freeze(child.topics.map(t)),
      });
    });
    const code = OWASP_KEY.exec(dto.name)?.[1].toUpperCase() ?? '';
    return new MenuCategory({
      id,
      title,
      shortName: optional(`${dto.name}.short`, nameOf(title, code)),
      description: optional(`${dto.name}.description`),
      code,
      lessons: Object.freeze(lessons),
    });
  }
}

/**
 * @param {string} title
 * @param {string} code
 */
function nameOf(title, code) {
  return code ? title.replace(`(${code})`, '').trim() : title;
}

/**
 * A stable fingerprint, so a poll that returns the same menu does not re-render.
 *
 * @param {readonly MenuCategory[]} menu
 */
export function menuSignature(menu) {
  return menu
    .map((c) => `${c.id}[${c.lessons.map((l) => `${l.id}:${l.complete ? 1 : 0}:${l.solved}/${l.total}`).join(',')}]`)
    .join('|');
}

/**
 * Whether every word of the query is in the title of the lesson, or in its name (`CSRF`), topics
 * or category. Searching in the text of the lessons is not possible yet.
 *
 * @param {MenuLesson} lesson
 * @param {MenuCategory} category
 * @param {string} query
 */
export function matchesQuery(lesson, category, query) {
  const text = searchable(
    [lesson.title, lesson.route.lessonName ?? '', ...lesson.topics, category.code, category.name].join(' ')
  );
  return searchable(query)
    .split(' ')
    .every((word) => text.includes(word));
}

/**
 * @param {MenuLesson} lesson
 * @param {string} query
 */
export function titleMatches(lesson, query) {
  return searchable(lesson.title).includes(searchable(query));
}

/**
 * Lower case, with single spaces for punctuation: "cross site" finds "Cross-Site".
 *
 * @param {string} text
 */
function searchable(text) {
  return text
    .toLowerCase()
    .replace(/[^\p{L}\p{N}]+/gu, ' ')
    .trim();
}
