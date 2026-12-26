/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.pages;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.owasp.webgoat.playwright.webgoat.PlaywrightTest.webGoatUrl;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import lombok.Getter;
import org.owasp.webgoat.playwright.webgoat.pages.lessons.LessonPage;
import org.owasp.webgoat.playwright.webgoat.helpers.Navigation;

/**
 * The WebGoat shell around the lessons: lesson overview, page navigation, hints, report card and
 * administration. Only relies on the ids, classes and roles the lessons and existing tests rely
 * on, so it works against every version of the shell.
 */
@Getter
public class ShellPage extends LessonPage {

  private final Locator menu;
  private final Locator lessonTitle;
  private final Locator visibleLessonPage;
  private final Locator hintContent;

  public ShellPage(Page page) {
    super(page);
    this.menu = page.locator("#lesson-overview");
    this.lessonTitle = page.locator("#lesson-title");
    this.visibleLessonPage = page.locator(".lesson-page-wrapper:visible");
    this.hintContent = page.locator("#lesson-hint-content");
  }

  public void openHash(String hash) {
    Navigation.navigate(getPage(), webGoatUrl("start.mvc#" + hash));
  }

  /** The home page: the bar to continue with a lesson, above the overview. */
  public void openHome() {
    openHash("overview");
    assertThat(getPage().locator("#overview-page")).isVisible();
  }

  /** The button in the top bar that names the lesson and opens the overview. */
  public Locator switcher() {
    return getPage().locator("#lesson-switcher");
  }

  /** Open the overview over the lesson; one that is already open stays open. */
  public void openOverview() {
    if (!"true".equals(switcher().getAttribute("aria-expanded"))) {
      switcher().click();
    }
    assertThat(menu).isVisible();
  }

  public Locator search() {
    return getPage().locator("#search");
  }

  /** The lessons the overview shows, by title. */
  public Locator shownLessons() {
    return menu.locator(".wg-overview-title");
  }

  /** The heading of a category; its accessible name starts with the full category title. */
  public Locator menuCategory(String category) {
    return menu.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(category));
  }

  public Locator menuLesson(String title) {
    return menu.locator(lessonLink(title));
  }

  private Locator lessonLink(String title) {
    return getPage()
        .getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(title).setExact(true));
  }

  /** The innermost menu entry holding the lesson link, including the completed mark. */
  public Locator menuEntry(String title) {
    return menu.locator("li").filter(new Locator.FilterOptions().setHas(lessonLink(title))).last();
  }

  /** The button in the overview that names the track the user follows. */
  public Locator pathSwitcher() {
    return getPage().locator("#path-switcher");
  }

  /** Follow a track by its title, or "Every lesson" for all of them. The overview must be open. */
  public void choosePath(String title) {
    pathSwitcher().click();
    getPage()
        .locator("#path-options")
        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(title))
        .click();
  }

  /** The numbered lessons of the track, in the overview. */
  public Locator pathLessons() {
    return getPage().locator("#path-lessons .wg-overview-title");
  }

  /** The level and topic badges under the lesson title. */
  public Locator lessonTags() {
    return getPage().locator("#lesson-tags li");
  }

  public Locator currentPageLink() {
    return getPage().locator("#lesson-page-controls .cur-page");
  }

  /** The links to the pages of the lesson. */
  public Locator pageLinks() {
    return getPage().locator("#lesson-page-controls").getByRole(AriaRole.LINK);
  }

  public Locator nextPageArrow() {
    return getPage().locator(".show-next-page");
  }

  public Locator previousPageArrow() {
    return getPage().locator(".show-prev-page");
  }

  public Locator showHintsButton() {
    return getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Show hints"));
  }

  public Locator resetLessonButton() {
    return getPage().getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Reset lesson"));
  }

  public Locator nextHint() {
    return getPage().locator("#show-next-hint");
  }

  public Locator previousHint() {
    return getPage().locator("#show-prev-hint");
  }

  public Locator visibleFeedback() {
    return getPage().locator(".attack-feedback:visible, .attack-output:visible");
  }
}
