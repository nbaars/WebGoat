---
layout: post
title: "Rewriting WebGoat's front end with Claude, without a build step"
description: "How an AI pair programmer replaced Backbone and RequireJS with plain ES modules and Bootstrap 5, and the checks that let us trust the result."
author: Nanne Baars
---

![The old WebGoat interface next to the new one]({{ "/blog/images/before-after.jpg" | relative_url }})

In December 2026 we replaced the whole browser side of OWASP WebGoat. Backbone, RequireJS, Underscore and Bootstrap 3 are gone. In their place is a shell of plain ES modules on Bootstrap 5, with a light and a dark theme, and still no build step.

Most of the code was written by Claude, Anthropic's AI model, working in the repository with me as the maintainer. I set the direction, reviewed every change and decided what got merged. This post is about how that worked, and why we could trust the result. Future posts go deeper into the setup, the checks and the tests.

## Why the old shell had to go

WebGoat's front end was built in the Backbone and RequireJS era. It still worked, but every change was slow, and some bugs were impossible to see.

The best example: two versions of jQuery raced for the global `$`. The Vulnerable Components lesson needs jQuery 2.1.4 on purpose, and the rest of the shell used 3.4.1. RequireJS loaded scripts asynchronously, so which one won depended on timing. Opening the JWT lesson 8 times on `main` gave jQuery 2.1.4 three times and 3.4.1 five times. On top of that, `webgoat.customjs.jqueryVuln`, the handle that lesson relied on, was `undefined`.

[Add a sentence or two in your own words: what else annoyed you about the old shell, and why now was the time.]

## The rules we gave ourselves

Before any code changed, we fixed a few constraints:

- **No build step.** WebGoat is a Java project. Contributors should not need Node, a bundler or a `package.json` to change a lesson. Browsers support ES modules natively, so the shell is served as plain files by Spring Boot.
- **The lessons keep working unchanged.** There are more than 50 lessons, each with its own HTML, forms and scripts. The contract with them stays the same: form attributes, `webgoat.customjs`, `polyglot`, `.lesson-page-wrapper` and the hash routes.
- **The vulnerabilities stay vulnerable.** Lesson HTML, server feedback and hints still go through jQuery `.html()` on purpose, so inline lesson scripts and the XSS lessons keep working. Everywhere else, the shell builds its DOM with `textContent`.
- **Every change is tested in a real browser.** More on that below.

These rules went into `AGENTS.md`, the file at the root of the repository that tells an AI agent how the project works. It describes the stack, the lesson contract, the architecture rules and the commands to verify a change. When the rules changed, the file changed in the same pull request.

## What the new shell looks like

The shell is now 32 small modules in `static/js/goatApp/`, about 3,300 lines in total. Each file starts with `// @ts-check`, and types are written in JSDoc, so the editor checks them without a TypeScript compiler.

The structure is deliberately boring:

- **Domain objects:** `Lesson`, `LessonPage`, `Assignment`, `Progress` and `Hint`.
- **Routes as data:** `#lesson/:name` and `#lesson/:name/:page`, parsed in one place.
- **One small store** for the state of the page.
- **A typed event bus** on top of `EventTarget`, with event names in a frozen constant:

```js
export const AppEvent = Object.freeze({
  ROUTE_CHANGED: 'route:changed',
  LESSON_LOADED: 'lesson:loaded',
  ASSIGNMENT_SOLVED: 'assignment:solved',
  LESSON_RESET: 'lesson:reset',
  REQUEST_FAILED: 'request:failed',
});
```

- **A tiny DOM builder,** `h()`, instead of a template library. Text always goes through `textContent`:

```js
export function h(tag, attrs = {}, ...children) {
  const el = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (value === false || value === null || value === undefined) continue;
    if (typeof value === 'function') {
      el.addEventListener(key.replace(/^on/, ''), value);
    } else if (key === 'class') {
      el.className = String(value);
    } else {
      el.setAttribute(key, value === true ? '' : String(value));
    }
  }
  append(el, children);
  return el;
}
```

Scripts now load in a fixed order. `$` is always jQuery 4, and the deliberately old jQuery 2.1.4 is only where the Vulnerable Components lesson needs it.

## The new look

![The light theme with the lesson menu folded into a rail]({{ "/blog/images/light-theme-rail.jpg" | relative_url }})

The same work gave WebGoat a new interface on Bootstrap 5:

- A light and a dark theme through `data-bs-theme`. Dark is the default, and the choice is remembered.
- A lesson menu grouped by the OWASP Top 10, with a progress ring for each category.
- On large screens, the menu folds into a 72 px rail, which gives a lesson 208 px more width. Press `[` to toggle it.
- Search in the top bar, a drawer on small screens, and feedback that flashes green or red after every answer.

![Switching themes and folding the menu]({{ "/blog/images/theme-and-rail.gif" | relative_url }})

## How we split the work

We did not do this in one giant change. It came in a series of pull requests, each one reviewable on its own:

| Pull request | What it did |
| --- | --- |
| [#2617](https://github.com/WebGoat/WebGoat/pull/2617) | The new shell: ES modules, Bootstrap 5, light and dark theme, with a Bootstrap 3 compatibility layer for the lessons |
| [#2618](https://github.com/WebGoat/WebGoat/pull/2618) | Moved every lesson to Bootstrap 5 and removed the compatibility layer |
| [#2619](https://github.com/WebGoat/WebGoat/pull/2619) | The collapsible menu rail |
| [#2623](https://github.com/WebGoat/WebGoat/pull/2623) | Removed the old shell: 38 files, about 1.3 MB |
| [#2629](https://github.com/WebGoat/WebGoat/pull/2629) | Replaced polling with server-sent events |

The compatibility layer in the first pull request was the key decision. It let the new shell ship while the lessons still used Bootstrap 3 classes, so the shell and the lessons could each be reviewed on their own.

## Why I could trust code I did not type

This is the question I get most. The answer is not the AI. It is the checks around it.

- **Real browsers on every change.** The browser tests run with Playwright in Chromium, Firefox and WebKit. For the rail alone, `./mvnw verify` ran 415 unit tests and 231 integration and browser tests, and the browser tests then ran again in Firefox and WebKit.
- **A demo that solves every lesson.** A profile starts WebGoat and lets a browser solve every lesson from start to finish. On the rail pull request it went from 0 to 47 of 47 lessons solved.
- **Screenshots before and after.** For the move to Bootstrap 5, Claude captured 47 affected lesson pages before and after, in dark and light, at desktop and phone width: 188 pairs, compared pixel by pixel and put in front of me to review. That caught regressions such as a photo covering a heading and a WebWolf icon hidden behind a card, all fixed before merge.
- **Every page, every error.** Before the old files were deleted, a script opened all 282 pages of all lessons and listed every failed request and JavaScript error, before and after the change.
- **Pull requests that say what was tested.** Each description lists the exact runs, the results and what was not tested, so a reviewer knows what to check by hand.

[Add your own view here: what Claude was good at, where it needed you, and a moment that surprised you.]

## What it cost and what it bought

The first pull request alone touched 254 files, with 11,953 lines added and 8,396 removed. Together, the rewrite, the Bootstrap 5 migration and the cleanup happened in the first week of December. [Optional, only if true for you: how long this would have taken you without AI.]

What we got:

- A front end that new contributors can read in an afternoon, with no build tools to install.
- A UI that works on a phone and in a dark room.
- Fewer bugs. The tests found several that had nothing to do with the vulnerabilities we put there on purpose. That is the topic of a later post.

## What's next

This is the first post in a series on building WebGoat with AI. Next up: how we verified the Bootstrap 5 migration with 188 screenshot pairs, and the `AGENTS.md` file that makes an agent useful in a repository.

The new WebGoat ships in release 2026.6. You can follow along, or try `main` today, on [GitHub](https://github.com/WebGoat/WebGoat).
