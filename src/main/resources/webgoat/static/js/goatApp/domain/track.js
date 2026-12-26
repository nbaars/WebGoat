// @ts-check
/**
 * Texts of a track. A built-in track has label keys; a track imported from a
 * file has the texts its file gave, which are never looked up as labels.
 */

import { t } from '../core/i18n.js';

/** @typedef {import('../core/api.js').TrackDto} TrackDto */
/** @typedef {import('./menu.js').MenuCategory} MenuCategory */
/** @typedef {import('./menu.js').MenuLesson} MenuLesson */

/** @param {TrackDto} track */
export function trackTitle(track) {
  return track.imported ? track.title : t(track.title);
}

/** @param {TrackDto} track */
export function trackDescription(track) {
  if (track.imported) return track.description ?? '';
  return track.description ? t(track.description) : '';
}

/** @param {TrackDto} track */
export function trackDetail(track) {
  if (track.imported) return t('path.imported.detail');
  return track.detail ? t(track.detail) : '';
}

/** @param {TrackDto} track */
export function trackLevel(track) {
  return track.level ? t(track.level) : t('path.imported.level');
}

/**
 * The menu entries of the lessons of a track, in its order. A lesson that is not in the menu (for
 * example one left out with `EXCLUDE_LESSONS`) is skipped.
 *
 * @param {TrackDto} track
 * @param {readonly MenuCategory[]} menu
 * @returns {MenuLesson[]}
 */
export function trackLessons(track, menu) {
  const lessons = menu.flatMap((category) => category.lessons);
  return track.lessons.flatMap((name) => lessons.find((lesson) => lesson.route.lessonName === name) ?? []);
}
