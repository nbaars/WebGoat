// @ts-check
/** How the overview, the home page and the top bar write the progress on a lesson or category. */

import { t } from '../core/i18n.js';
import { LessonStatus } from '../domain/menu.js';

/** @typedef {import('../domain/menu.js').MenuCategory} MenuCategory */
/** @typedef {import('../domain/menu.js').MenuLesson} MenuLesson */

/**
 * "Solved", "2 of 6 assignments" or "6 assignments".
 *
 * @param {MenuLesson} lesson
 */
export function lessonProgressText({ status, solved, total }) {
  if (status === LessonStatus.SOLVED) return t('overview.solved');
  if (status === LessonStatus.BUSY) return t('overview.assignments.solved', { solved, total });
  return total === 1 ? t('overview.assignment') : t('overview.assignments', { total });
}

/** @param {MenuCategory} category */
export function categoryProgressText({ solved, lessons }) {
  return t('overview.lessons.solved', { solved, total: lessons.length });
}

/**
 * "A7 Authentication Failures"
 *
 * @param {MenuCategory} category
 */
export function categoryLabel({ code, name }) {
  return code ? `${code} ${name}` : name;
}
