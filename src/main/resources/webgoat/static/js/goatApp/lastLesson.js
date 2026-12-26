// @ts-check
/**
 * The lesson page a user had open last, so the overview can offer to continue there. It is only
 * kept in this browser, per user, because several people can use one computer in a class.
 */

import { Route, RouteKind } from './router.js';

/** @typedef {import('./core/store.js').Store<import('./state.js').AppState>} AppStore */

const STORAGE_KEY = 'webgoat.lastLesson';

/**
 * @param {AppStore} store
 * @param {string} username
 */
export function rememberLastLesson(store, username) {
  const key = `${STORAGE_KEY}.${username}`;
  store.set({ lastLesson: read(key) });
  store.watch(
    (s) => s.route,
    (route) => {
      if (route.kind !== RouteKind.LESSON) return;
      store.set({ lastLesson: route });
      try {
        localStorage.setItem(key, route.hash);
      } catch {
        // Storage blocked: remembered until the page closes.
      }
    }
  );
}

/** @param {string} key */
function read(key) {
  try {
    const route = Route.parse(localStorage.getItem(key) ?? '');
    return route.kind === RouteKind.LESSON ? route : null;
  } catch {
    return null;
  }
}
