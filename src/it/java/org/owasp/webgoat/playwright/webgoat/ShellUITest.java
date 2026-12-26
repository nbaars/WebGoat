/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FormData;
import com.microsoft.playwright.options.FilePayload;
import com.microsoft.playwright.options.RequestOptions;
import com.microsoft.playwright.options.SelectOption;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.owasp.webgoat.container.lessons.LessonName;
import org.owasp.webgoat.playwright.webgoat.helpers.Authentication;
import org.owasp.webgoat.playwright.webgoat.pages.ShellPage;
import org.owasp.webgoat.playwright.webgoat.pages.WebGoatLoginPage;

/**
 * Behaviour of the shell around the lessons. These tests guard the contract between the shell
 * and the lessons while the shell is rewritten.
 */
class ShellUITest extends PlaywrightTest {

  private static final LessonName HTTP_BASICS = new LessonName("HttpBasics");
  private static final LessonName INSECURE_LOGIN = new LessonName("InsecureLogin");

  @Nested
  @DisplayName("Navigation")
  class Navigation {

    @Test
    @DisplayName("choosing a lesson in the overview opens its first page")
    void openLessonFromMenu(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.openHash("lesson/WebGoatIntroduction.lesson");
      assertThat(shell.getLessonTitle()).hasText("WebGoat");

      shell.openOverview();
      shell.menuLesson("HTTP Basics").click();

      assertThat(shell.getLessonTitle()).hasText("HTTP Basics");
      assertThat(shell.getPage()).hasURL(Pattern.compile("#lesson/HttpBasics\\.lesson$"));
      assertThat(shell.currentPageLink()).hasText("1");
      assertThat(shell.getVisibleLessonPage()).hasCount(1);
    }

    @Test
    @DisplayName("the arrows and page links move through the pages of a lesson")
    void pageThroughLesson(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(HTTP_BASICS);
      assertThat(shell.previousPageArrow()).isHidden();

      shell.nextPageArrow().click();
      assertThat(shell.currentPageLink()).hasText("2");
      assertThat(shell.getPage()).hasURL(Pattern.compile("#lesson/HttpBasics(\\.lesson)?/1$"));

      shell.navigateTo(5);
      assertThat(shell.currentPageLink()).hasText("5");

      shell.previousPageArrow().click();
      assertThat(shell.currentPageLink()).hasText("4");
      assertThat(shell.getVisibleLessonPage()).hasCount(1);
    }

    @Test
    @DisplayName("a link to a page opens that page directly")
    void deepLinkToPage(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.openHash("lesson/HttpBasics.lesson/3");

      assertThat(shell.getLessonTitle()).hasText("HTTP Basics");
      assertThat(shell.currentPageLink()).hasText("4");
      assertThat(shell.getVisibleLessonPage()).hasCount(1);
      assertThat(shell.getVisibleLessonPage().locator("input[name='magic_answer']")).isVisible();
    }

    @ParameterizedTest(name = "{0} has {1} pages")
    @CsvSource({"IDOR, 6", "AuthBypass, 2", "VulnerableComponents, 13", "JWT, 20"})
    @DisplayName("all pages of a lesson can be opened")
    void allPagesAreAvailable(String lesson, int pages, Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(new LessonName(lesson));

      assertThat(shell.pageLinks()).hasCount(pages);
      shell.pageLink(pages).click();
      assertThat(shell.currentPageLink()).hasText(String.valueOf(pages));
      assertThat(shell.getVisibleLessonPage()).hasCount(1);
    }

    @Test
    @DisplayName("an address without a known route keeps the lesson page open")
    void unknownHashKeepsPageOpen(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.openHash("lesson/HttpBasics.lesson/3");
      var answer = shell.getVisibleLessonPage().locator("input[name='magic_answer']");
      answer.fill("42");

      for (var hash : new String[] {"", "unknown"}) {
        // Wait until the shell has handled the new address before checking the page.
        shell
            .getPage()
            .evaluate(
                "hash => new Promise(done => {"
                    + " addEventListener('hashchange', () => setTimeout(done), { once: true });"
                    + " location.hash = hash; })",
                hash);

        assertThat(shell.getLessonTitle()).hasText("HTTP Basics");
        assertThat(shell.currentPageLink()).hasText("4");
        assertThat(answer).isVisible();
        assertThat(answer).hasValue("42");
      }

      shell.previousPageArrow().click();
      assertThat(shell.currentPageLink()).hasText("3");
    }
  }

  @Nested
  @DisplayName("Lesson tags")
  class Tags {

    @Test
    @DisplayName("a lesson shows its level, then its topics, under the title")
    void lessonShowsLevelAndTopics(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(new LessonName("PromptInjection"));

      assertThat(shell.lessonTags()).hasText(new String[] {"Intermediate", "AI", "Injection"});
    }

    @Test
    @DisplayName("a challenge shows only its level, so the badges do not give the solution away")
    void challengeShowsOnlyItsLevel(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(new LessonName("Challenge5"));

      assertThat(shell.lessonTags()).hasText(new String[] {"Advanced"});
    }

    @Test
    @DisplayName("the overviews have no badges")
    void overviewsHaveNoTags(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(HTTP_BASICS);
      assertThat(shell.lessonTags()).hasText(new String[] {"Beginner", "Basics"});

      shell.openHash("reportCard");

      assertThat(shell.lessonTags()).hasCount(0);
    }
  }

  @Nested
  @DisplayName("Paths")
  class Paths {

    @Test
    @DisplayName("a new user sees every lesson, grouped by category")
    void everyLessonByDefault(Browser browser) {
      var shell = new ShellPage(Authentication.newUser(browser));
      shell.open(HTTP_BASICS);

      shell.openOverview();
      assertThat(shell.pathSwitcher()).containsText("Every lesson");
      assertThat(shell.menuCategory("General")).isVisible();
    }

    @Test
    @DisplayName("choosing a path shows only its lessons, in order, and stays after a reload")
    void choosePath(Browser browser) {
      var shell = new ShellPage(Authentication.newUser(browser));
      shell.open(HTTP_BASICS);

      shell.openOverview();
      shell.choosePath("New to web security");

      assertThat(shell.pathSwitcher()).containsText("New to web security");
      assertThat(shell.pathLessons().first()).hasText("WebGoat");
      assertThat(shell.pathLessons()).hasCount(9);
      assertThat(shell.menuCategory("General")).hasCount(0);
      assertThat(shell.menuLesson("HTTP Basics")).hasAttribute("aria-current", "page");

      shell.getPage().reload();
      shell.openOverview();

      assertThat(shell.pathSwitcher()).containsText("New to web security");
      assertThat(shell.pathLessons()).hasCount(9);
    }

    @Test
    @DisplayName("a lesson of the path opens from the overview, and 'Every lesson' in the switcher brings the categories back")
    void openLessonAndGoBack(Browser browser) {
      var shell = new ShellPage(Authentication.newUser(browser));
      shell.open(HTTP_BASICS);
      shell.openOverview();
      shell.choosePath("Show me the AI attacks");

      shell.menuLesson("Indirect Prompt Injection (MCP)").click();

      assertThat(shell.getPage()).hasURL(Pattern.compile("#lesson/PromptInjection\\.lesson$"));
      shell.openOverview();
      shell.choosePath("Every lesson");
      assertThat(shell.pathSwitcher()).containsText("Every lesson");
      assertThat(shell.menuCategory("General")).isVisible();
    }
  }

  @Nested
  @DisplayName("Path picker")
  class PathPicker {

    private ShellPage startPage(Browser browser) {
      var page = Authentication.newUser(browser);
      org.owasp.webgoat.playwright.webgoat.helpers.Navigation.navigate(
          page, webGoatUrl("start.mvc"));
      return new ShellPage(page);
    }

    @Test
    @DisplayName("a new user lands on the path picker, without the overview")
    void newUserSeesPicker(Browser browser) {
      var shell = startPage(browser);

      assertThat(shell.getPage()).hasURL(Pattern.compile("#choosePath$"));
      assertThat(shell.getPage().locator("#choose-path-title"))
          .hasText("Where do you want to start?");
      assertThat(shell.switcher()).isHidden();
      assertThat(shell.getMenu()).isHidden();
      assertThat(shell.getPage().locator("#pick-first-steps"))
          .hasAttribute("aria-pressed", "true");
      assertThat(shell.getPage().locator(".wg-pick")).hasCount(4);
      assertThat(shell.getPage().locator("#pick-everything .wg-tag"))
          .hasText(Pattern.compile("^\\d+ lessons$"));
    }

    @Test
    @DisplayName("starting a path opens its first lesson, and the next visit skips the picker")
    void startPath(Browser browser) {
      var shell = startPage(browser);

      shell.getPage().locator("#pick-developer").click();
      assertThat(shell.getPage().locator("#choose-path-picked")).hasText("I build web apps");
      assertThat(shell.getPage().locator(".wg-choose-lessons li").first())
          .containsText("SQL Injection (intro)");
      shell.getPage().locator("#choose-path-start").click();

      assertThat(shell.getPage()).hasURL(Pattern.compile("#lesson/SqlInjection\\.lesson$"));
      shell.openOverview();
      assertThat(shell.pathSwitcher()).containsText("I build web apps");

      org.owasp.webgoat.playwright.webgoat.helpers.Navigation.navigate(
          shell.getPage(), webGoatUrl("start.mvc"));
      assertThat(shell.getPage()).hasURL(Pattern.compile("#overview$"));
      assertThat(shell.pathLessons()).hasCount(12);
    }

    @Test
    @DisplayName("skipping shows every lesson")
    void skip(Browser browser) {
      var shell = startPage(browser);

      shell.getPage().locator("#choose-path-skip").click();

      assertThat(shell.getPage()).hasURL(Pattern.compile("#overview$"));
      assertThat(shell.pathSwitcher()).containsText("Every lesson");
      assertThat(shell.menuCategory("General")).isVisible();
    }

    private void importPathFile(ShellPage shell, String yaml) {
      shell
          .getPage()
          .locator("#choose-path-file")
          .setInputFiles(
              new FilePayload(
                  "workshop.yaml", "application/yaml", yaml.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("a path file from a teacher becomes a card, and starting it follows that path")
    void importPathFile(Browser browser) {
      var shell = startPage(browser);

      importPathFile(
          shell,
          """
          title: Team workshop
          description: The lessons we go through together.
          lessons:
            - SqlInjection
            - LessonFromTheFuture
            - PromptInjection
          """);

      assertThat(shell.getPage().locator("#choose-path-import-message"))
          .containsText("Imported: Team workshop.");
      assertThat(shell.getPage().locator("#choose-path-import-message"))
          .containsText("LessonFromTheFuture");
      assertThat(shell.getPage().locator(".wg-pick.selected")).containsText("Team workshop");
      assertThat(shell.getPage().locator("#choose-path-picked")).hasText("Team workshop");

      shell.getPage().locator("#choose-path-start").click();

      assertThat(shell.getPage()).hasURL(Pattern.compile("#lesson/SqlInjection\\.lesson$"));
      shell.openOverview();
      assertThat(shell.pathSwitcher()).containsText("Team workshop");
      assertThat(shell.pathLessons()).hasText(new String[] {"SQL Injection (intro)", "Indirect Prompt Injection (MCP)"});
    }

    @Test
    @DisplayName("a file that is not a path file is refused with the reason")
    void importInvalidFile(Browser browser) {
      var shell = startPage(browser);

      importPathFile(shell, "lessons: [SqlInjection]");

      assertThat(shell.getPage().locator("#choose-path-import-message"))
          .hasText("The file has no title.");
      assertThat(shell.getPage().locator(".wg-pick")).hasCount(4);
    }

    @Test
    @DisplayName("'Help me choose' in the path switcher opens the picker on the current path")
    void reopenFromMenu(Browser browser) {
      var shell = new ShellPage(Authentication.newUser(browser));
      shell.open(HTTP_BASICS);
      shell.openOverview();
      shell.choosePath("Show me the AI attacks");

      shell.pathSwitcher().click();
      shell.getPage().locator("#path-option-guide").click();

      assertThat(shell.getPage().locator("#pick-ai")).hasAttribute("aria-pressed", "true");
    }
  }

  @Nested
  @DisplayName("Lesson overview")
  class LessonOverview {

    private static final RequestOptions ANSWER =
        RequestOptions.create().setForm(FormData.create().set("person", "goat"));

    private ShellPage newUser(Browser browser) {
      var shell = new ShellPage(Authentication.newUser(browser));
      shell.openHome();
      return shell;
    }

    /** One of the 4 assignments of HTTP Basics is solved, and all of Insecure Login. */
    private static void solveSome(Page page) {
      assertThat(page.request().post(webGoatUrl("HttpBasics/attack1"), ANSWER)).isOK();
      var login = FormData.create().set("username", "CaptainJack").set("password", "BlackPearl");
      assertThat(
              page.request()
                  .post(webGoatUrl("InsecureLogin/task"), RequestOptions.create().setForm(login)))
          .isOK();
    }

    @Test
    @DisplayName("the overview shows the progress on lessons and categories, also of answers from elsewhere")
    void progress(Browser browser) {
      var shell = newUser(browser);
      var page = shell.getPage();
      assertThat(shell.menuCategory("(A7) Authentication Failures, 0 / 9")).isVisible();

      solveSome(page);

      assertThat(shell.menuCategory("(A7) Authentication Failures, 1 / 9")).isVisible();
      assertThat(shell.menuEntry("Insecure Login").locator(".lesson-complete")).isVisible();
      assertThat(shell.menuEntry("HTTP Basics").locator(".wg-overview-busy")).hasText("1/4");
      assertThat(shell.menuEntry("JWT tokens").locator(".lesson-complete, .wg-overview-busy"))
          .hasCount(0);
      assertThat(page.locator("#overall-progress")).hasText(Pattern.compile("^1 / \\d+$"));
      assertThat(page.locator("#overall-assignments")).hasText(Pattern.compile("^2 / \\d+$"));
    }

    @Test
    @DisplayName("the filters show the lessons in progress, solved or not started")
    void filters(Browser browser) {
      var shell = newUser(browser);
      solveSome(shell.getPage());
      var busy = shell.getPage().locator("#filter-busy");
      assertThat(busy).hasText("In progress 1");

      busy.click();
      assertThat(shell.shownLessons()).hasText(new String[] {"HTTP Basics"});
      assertThat(shell.menuCategory("General")).isVisible();
      assertThat(shell.menuCategory("(A7) Authentication Failures")).hasCount(0);

      shell.getPage().locator("#filter-solved").click();
      assertThat(shell.shownLessons()).hasText(new String[] {"Insecure Login"});

      shell.search().fill("sql");
      assertThat(shell.shownLessons()).hasCount(0);
      assertThat(shell.getMenu()).containsText("No lessons here. Try another search or filter.");

      shell.getPage().locator("#filter-new").click();
      assertThat(shell.menuLesson("SQL Injection (intro)")).isVisible();
      assertThat(shell.menuLesson("Insecure Login")).hasCount(0);
    }

    @Test
    @DisplayName("pointing at a lesson or category describes it in the bar, which then goes back")
    void describesLesson(Browser browser) {
      var shell = newUser(browser);
      var bar = shell.getPage().locator("#home-hero");
      assertThat(bar).containsText("Up next");
      assertThat(bar.locator("#home-title")).hasText("WebGoat");
      var height = bar.boundingBox().height;

      shell.menuLesson("JWT tokens").hover();
      assertThat(bar.locator("#home-title")).hasText("JWT tokens");
      assertThat(bar).containsText("A7 Authentication Failures");
      assertThat(bar).containsText("Tamper with JSON Web Tokens");
      assertThat(bar).containsText("8 assignments");
      assertThat(bar).containsText("Advanced");
      assertThat(bar).containsText("Authentication, Cryptography");
      assertThat(bar.boundingBox().height).isEqualTo(height);

      shell.menuCategory("(A3) Software Supply Chain Failures").hover();
      assertThat(bar.locator("#home-title")).hasText("Software Supply Chain Failures");
      assertThat(bar).containsText("0 of 1 lessons solved");

      shell.getPage().mouse().move(2, 2);
      assertThat(bar.locator("#home-title")).hasText("WebGoat");

      // The keyboard does the same.
      shell.menuLesson("HTTP Proxies").focus();
      assertThat(bar.locator("#home-title")).hasText("HTTP Proxies");
      shell.search().focus();
      assertThat(bar.locator("#home-title")).hasText("WebGoat");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
      "cross site, Cross-Site Request Forgeries",
      "CSRF, Cross-Site Request Forgeries",
      "xss, Cross Site Scripting",
      "password, Admin lost password",
      "injection sql, SQL Injection (intro)",
      "mcp, Indirect Prompt Injection (MCP)"
    })
    @DisplayName("search finds a lesson while typing")
    void search(String query, String title, Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.openHome();

      shell.search().pressSequentially(query);

      assertThat(shell.menuLesson(title)).isVisible();
      assertThat(shell.menuLesson("HTTP Proxies")).hasCount(0);
      // Typing never opens a lesson.
      assertThat(shell.getPage()).hasURL(Pattern.compile("#overview$"));

      shell.search().press("Escape");
      assertThat(shell.search()).hasValue("");
      assertThat(shell.menuLesson("HTTP Proxies")).isVisible();
    }

    @Test
    @DisplayName("Enter in the search box opens the lesson that matches best")
    void searchAndOpen(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(HTTP_BASICS);
      assertThat(shell.getLessonTitle()).hasText("HTTP Basics");

      shell.openOverview();
      assertThat(shell.search()).isFocused();
      shell.search().fill("ssrf");
      shell.search().press("Enter");

      assertThat(shell.getLessonTitle()).hasText("Server-Side Request Forgery");
      assertThat(shell.getMenu()).isHidden();

      // The next time every lesson is there again.
      shell.openOverview();
      assertThat(shell.search()).hasValue("");
      assertThat(shell.menuLesson("HTTP Basics")).isVisible();
    }

    @Test
    @DisplayName("while searching, the panel describes the lesson that Enter opens")
    void searchDescribesBestMatch(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(HTTP_BASICS);
      shell.openOverview();
      var described = shell.getPage().locator("#overview-detail strong");
      assertThat(described).hasText("HTTP Basics");

      shell.search().fill("jwt");
      assertThat(described).hasText("JWT tokens");

      // Pointing at another lesson goes first.
      shell.search().fill("cross site");
      assertThat(described).hasText("Cross-Site Request Forgeries");
      shell.menuLesson("Cross Site Scripting (stored)").hover();
      assertThat(described).hasText("Cross Site Scripting (stored)");
      shell.search().hover();
      assertThat(described).hasText("Cross-Site Request Forgeries");

      shell.search().fill("no such lesson");
      assertThat(described).hasCount(0);

      shell.search().press("Escape");
      assertThat(described).hasText("HTTP Basics");

      shell.search().fill("cross site");
      shell.search().press("Enter");
      assertThat(shell.getLessonTitle()).hasText("Cross-Site Request Forgeries");
    }

    @Test
    @DisplayName("on a path, search also finds the lessons outside it")
    void searchOutsidePath(Browser browser) {
      var shell = newUser(browser);
      shell.choosePath("I build web apps");
      assertThat(shell.pathLessons()).hasCount(12);

      shell.search().fill("sql");

      assertThat(shell.pathLessons())
          .hasText(new String[] {"SQL Injection (intro)", "SQL Injection (mitigation)"});
      assertThat(shell.getPage().locator("#outside-path .wg-overview-title"))
          .hasText(new String[] {"SQL Injection (advanced)"});
    }

    @Test
    @DisplayName("the last lesson of one user is not offered to another user of the same browser")
    void lastLessonIsPerUser(Browser browser) {
      var shell = newUser(browser);
      var page = shell.getPage();
      assertThat(page.locator("#home-continue")).hasText("Start lesson");
      shell.openHash("lesson/JWT.lesson/3");
      assertThat(shell.currentPageLink()).hasText("4");

      org.owasp.webgoat.playwright.webgoat.helpers.Navigation.navigate(page, webGoatUrl("logout"));
      org.owasp.webgoat.playwright.webgoat.helpers.Navigation.navigate(page, webGoatUrl("login"));
      // Another user in the same browser starts at the beginning.
      new WebGoatLoginPage(page)
          .login(Authentication.getTweety().name(), Authentication.getTweety().password());
      shell.openHome();
      assertThat(page.locator("#home-title")).not().hasText("JWT tokens");
    }

    @Test
    @DisplayName("the home page continues with the last lesson at the page that was open, until it is solved")
    void continueWithLastLesson(Browser browser) {
      var shell = newUser(browser);
      var page = shell.getPage();
      shell.openHash("lesson/JWT.lesson/3");
      assertThat(shell.currentPageLink()).hasText("4");

      page.locator("#home-link").click();
      assertThat(page.locator("#home-hero")).containsText("Continue where you left off");
      assertThat(page.locator("#home-title")).hasText("JWT tokens");
      page.locator("#home-continue").click();
      assertThat(page).hasURL(Pattern.compile("#lesson/JWT\\.lesson/3$"));

      shell.open(INSECURE_LOGIN);
      assertThat(shell.getLessonTitle()).hasText("Insecure Login");
      solveSome(page);
      shell.openHome();
      assertThat(page.locator("#home-hero")).containsText("Up next");
      assertThat(page.locator("#home-title")).hasText("JWT tokens");
    }

    @Test
    @DisplayName("the button in the top bar shows the lesson with its progress and opens the overview")
    void panel(Browser browser) {
      var shell = newUser(browser);
      var page = shell.getPage();
      assertThat(shell.switcher()).isHidden();
      shell.open(new LessonName("MissingFunctionAC"));

      assertThat(shell.switcher())
          .hasText(Pattern.compile("^A1\\s*Missing Function Level Access Control\\s*0/3$"));
      assertThat(shell.switcher()).hasAttribute("aria-expanded", "false");
      assertThat(shell.getMenu()).isHidden();

      shell.switcher().click();
      assertThat(shell.switcher()).hasAttribute("aria-expanded", "true");
      var current = shell.menuLesson("Missing Function Level Access Control");
      assertThat(current).hasAttribute("aria-current", "page");
      var detail = page.locator("#overview-detail");
      assertThat(detail).containsText("A hidden menu item is not a locked door.");
      shell.menuLesson("Password reset").hover();
      assertThat(detail).containsText("security questions");
      assertThat(detail).containsText("5 assignments");

      // Escape first closes the list of paths, then the panel.
      shell.pathSwitcher().click();
      page.keyboard().press("Escape");
      assertThat(page.locator("#path-options")).isHidden();
      assertThat(shell.getMenu()).isVisible();
      page.keyboard().press("Escape");
      assertThat(shell.getMenu()).isHidden();
      assertThat(shell.switcher()).isFocused();

      shell.switcher().click();
      assertThat(shell.getMenu()).isVisible();
      shell.getPage().locator("#header").click(new Locator.ClickOptions().setPosition(5, 5));
      assertThat(shell.getMenu()).isHidden();
    }

    @Test
    @DisplayName("the / key goes to the search box, but not while typing")
    void keyboardShortcut(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.openHash("lesson/HttpBasics.lesson/3");
      var answer = shell.getVisibleLessonPage().locator("input[name='magic_answer']");

      answer.press("/");
      assertThat(answer).hasValue("/");
      assertThat(shell.getMenu()).isHidden();

      shell.getLessonTitle().click();
      shell.getPage().keyboard().press("/");
      assertThat(shell.search()).isFocused();
      assertThat(shell.search()).hasValue("");
    }

    @Test
    @DisplayName("previous and next lesson follow the path, or the overview without one")
    void previousAndNextLesson(Browser browser) {
      var shell = newUser(browser);
      var page = shell.getPage();
      var previous = page.locator("#previous-lesson");
      var next = page.locator("#next-lesson");
      shell.open(new LessonName("WebGoatIntroduction"));
      assertThat(previous).isHidden();
      assertThat(next).hasText(Pattern.compile("Next lesson\\s*WebWolf"));

      shell.open(new LessonName("SqlInjection"));
      assertThat(next).containsText("SQL Injection (advanced)");
      shell.openOverview();
      shell.choosePath("I build web apps");
      assertThat(previous).isHidden();
      assertThat(next).containsText("SQL Injection (mitigation)");

      page.keyboard().press("Escape");
      next.click();
      assertThat(shell.getLessonTitle()).hasText("SQL Injection (mitigation)");
      assertThat(previous).containsText("SQL Injection (intro)");
    }

    @Test
    @DisplayName("on a phone the overview is one column that fits the screen")
    void smallScreen(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      var page = shell.getPage();
      page.setViewportSize(390, 800);
      shell.open(HTTP_BASICS);

      shell.openOverview();
      var lesson = shell.menuLesson("JWT tokens");
      lesson.scrollIntoViewIfNeeded();
      assertThat(lesson.boundingBox().width).isGreaterThan(280);
      assertThat(page.evaluate("() => document.documentElement.scrollWidth <= window.innerWidth"))
          .isEqualTo(true);
      lesson.click();
      assertThat(shell.getLessonTitle()).hasText("JWT tokens");
      assertThat(shell.getMenu()).isHidden();
    }
  }

  @Nested
  @DisplayName("Assignments")
  class Assignments {

    @Test
    @DisplayName("solving an assignment shows feedback, the check mark, a green page link and a solved lesson in the overview")
    void solveAssignment(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.resetLesson(INSECURE_LOGIN);
      shell.open(INSECURE_LOGIN);
      shell.navigateTo(2);

      var page = shell.getVisibleLessonPage();
      page.getByPlaceholder("username").fill("CaptainJack");
      page.getByPlaceholder("password").fill("BlackPearl");
      page.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Submit")).click();

      assertThat(page.locator(".attack-feedback")).containsText("Congratulations");
      assertThat(page.locator(".assignment-success i")).not().hasClass(Pattern.compile("\\bhidden\\b"));
      assertThat(shell.getPage().locator(".attack-link.solved-true")).hasText("2");

      // The bar is green while the solved page is still open.
      assertThat(shell.currentPageLink()).hasText("2");
      var barColor =
          shell
              .getPage()
              .locator(".wg-page[aria-current='page']")
              .evaluate("bar => getComputedStyle(bar, '::before').backgroundColor");
      assertThat(barColor).isEqualTo("rgb(74, 222, 128)");

      shell.openOverview();
      assertThat(shell.menuEntry("Insecure Login").locator(".lesson-complete")).isVisible();
    }

    @Test
    @DisplayName("the feedback lights up after every answer, also when the text is the same")
    void repeatedFeedback(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.open(new LessonName("TimingAttacks"));
      shell.navigateTo(8);
      var page = shell.getVisibleLessonPage();
      var feedback = page.locator(".attack-feedback");
      page.locator("input[value='early-exit']").check();

      // Two wrong answers with the same feedback, then the correct one.
      for (var repair : new String[] {"string-equals", "string-equals", "message-digest"}) {
        var solved = repair.equals("message-digest");
        page.locator("input[value='%s']".formatted(repair)).check();
        page.getByRole(
                AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Review the repair"))
            .click();
        shell
            .getPage()
            .waitForFunction(
                "([el, color]) => el.getAnimations().some(a =>"
                    + " a.effect.getKeyframes()[0].backgroundColor.includes(color))",
                Arrays.asList(
                    feedback.elementHandle(), solved ? "--wg-ok" : "--wg-accent-text"));
        assertThat(feedback)
            .containsText(solved ? "Correct." : "merely makes measurement harder");
        shell
            .getPage()
            .waitForFunction("el => el.getAnimations().length === 0", feedback.elementHandle());
      }
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "CIA",
          "CrossSiteScripting",
          "HiddenInstructions",
          "HttpBasics",
          "JWT",
          "McpConfigTrust",
          "OpenRedirect",
          "PromptInjection",
          "SqlInjectionAdvanced",
          "WebAuthn"
        })
    @DisplayName("all quizzes look the same, drawn by the shell without a stylesheet or script of their own")
    void quizzes(String lesson, Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.open(new LessonName(lesson));

      var page = shell.getPage();
      assertThat(page.locator("link[href*='/css/quiz.css'], script[src*='/js/quiz.js']"))
          .hasCount(0);
      assertThat(page.locator(".attack-container.quiz .attack-feedback")).hasCount(1);
      var question = page.locator(".quiz_question.lesson-question").first();
      assertThat(question.locator("legend")).hasText(Pattern.compile("^1\\."));
      assertThat(question.locator(".form-check > .form-check-input + .form-check-label"))
          .not()
          .hasCount(0);
      assertThat(question).hasCSS("border-top-width", "1px");
      assertThat(question).not().hasCSS("border-top-color", "rgb(255, 255, 255)");
    }

    @Test
    @DisplayName("a click on a page link still works when the progress changes during the click")
    void progressChangesDuringClick(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.resetLesson(HTTP_BASICS);
      shell.open(HTTP_BASICS);
      shell.navigateTo(2);
      var page = shell.getPage();
      assertThat(page).hasURL(Pattern.compile("HttpBasics\\.lesson/1$"));
      assertThat(page.locator(".attack-link.solved-true")).hasCount(0);

      shell.pageLink(3).hover();
      page.mouse().down();
      var answer = RequestOptions.create().setForm(FormData.create().set("person", "goat"));
      assertThat(page.request().post(webGoatUrl("HttpBasics/attack1"), answer)).isOK();
      // The server tells the page that the progress changed.
      assertThat(page.locator(".attack-link.solved-true")).hasCount(1);
      page.mouse().up();

      assertThat(page).hasURL(Pattern.compile("HttpBasics\\.lesson/2$"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/WebGoat/csrf/feedback", "/WebGoat/csrf/feedback/message"})
    @DisplayName("a page follows its assignment, whichever of the assignment's paths the server tracks")
    void pathOfTrackedAssignment(String path, Browser browser) {
      // An assignment with several mappings is tracked under one of them. Java does not define
      // which one, and on some computers CSRF page 7 is tracked under its example form.
      var shell = new ShellPage(Authentication.tweety(browser));
      var page = shell.getPage();
      var progress = "[{\"assignment\":{\"name\":\"CSRFFeedback\",\"path\":\"%s\"},\"solved\":true}]";
      var hints = "[{\"hint\":\"Look at the content type\",\"assignmentPath\":\"%s\"}]";
      page.route("**/service/lessonoverview.mvc/CSRF", route -> json(route, progress.formatted(path)));
      page.route("**/service/hint.mvc", route -> json(route, hints.formatted(path)));

      shell.openHash("lesson/CSRF.lesson/6");
      assertThat(shell.currentPageLink()).hasText("7");
      assertThat(page.locator(".attack-link.solved-true")).hasText("7");

      shell.showHintsButton().click();
      assertThat(shell.getHintContent()).hasText("Look at the content type");
    }

    private static void json(Route route, String body) {
      route.fulfill(new Route.FulfillOptions().setContentType("application/json").setBody(body));
    }

    @Test
    @DisplayName("resetting a lesson clears feedback, output and progress")
    void resetLesson(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.open(INSECURE_LOGIN);
      shell.navigateTo(2);
      var page = shell.getVisibleLessonPage();
      page.getByPlaceholder("username").fill("CaptainJack");
      page.getByPlaceholder("password").fill("wrong");
      page.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Submit")).click();
      assertThat(page.locator(".attack-feedback")).isVisible();

      shell.resetLessonButton().click();

      assertThat(shell.visibleFeedback()).hasCount(0);
      assertThat(shell.getPage().locator(".attack-link.solved-true")).hasCount(0);
      assertThat(shell.getPage().locator(".attack-link.solved-false")).hasCount(1);
    }
  }

  @Test
  @DisplayName("hints of the current page can be shown and browsed")
  void hints(Browser browser) {
    var shell = new ShellPage(Authentication.sylvester(browser));
    shell.openHash("lesson/HttpBasics.lesson/3");

    shell.showHintsButton().click();
    assertThat(shell.getHintContent()).hasText("You can use developer tools in your browser to inspect the HTML source");
    assertThat(shell.previousHint()).not().isVisible();

    shell.nextHint().click();
    assertThat(shell.getHintContent()).hasText("Search for the form tag in the HTML source");

    shell.previousHint().click();
    assertThat(shell.getHintContent()).hasText("You can use developer tools in your browser to inspect the HTML source");
  }

  @Test
  @DisplayName("hints show the addresses of this WebGoat and WebWolf and the user's name")
  void hintsWithAddresses(Browser browser) {
    var shell = new ShellPage(Authentication.sylvester(browser));
    shell.openHash("lesson/XXE.lesson/10");
    shell.showHintsButton().click();
    for (int hint = 1; hint < 4; hint++) {
      shell.nextHint().click();
    }

    assertThat(shell.getHintContent())
        .containsText(Pattern.compile("https?://[^/\\s]+:\\d+/WebGoat/xxe/sampledtd"));
    shell.nextHint().click();
    assertThat(shell.getHintContent())
        .containsText(
            Pattern.compile(
                "https?://[^/\\s]+:\\d+/WebWolf/files/%s/test\\.dtd"
                    .formatted(Authentication.getSylvester().name())));
    assertThat(shell.getHintContent()).not().containsText("[[");
  }

  @Nested
  @DisplayName("Live updates")
  class LiveUpdates {

    // What the old shell asked for every few seconds.
    private static final Pattern POLLED =
        Pattern.compile(".*/(service/lessonmenu\\.mvc|service/lessonoverview\\.mvc/.*|mail/count)$");

    private static final RequestOptions ANSWER =
        RequestOptions.create().setForm(FormData.create().set("person", "goat"));

    @Test
    @DisplayName("the page does not ask for changes, and the server tells it about an answer from elsewhere")
    void answerFromElsewhere(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.resetLesson(HTTP_BASICS);
      shell.open(HTTP_BASICS);
      var page = shell.getPage();
      List<String> requests = new CopyOnWriteArrayList<>();
      page.onRequest(
          request -> {
            if (POLLED.matcher(request.url()).matches()) requests.add(request.url());
          });
      waitUntilQuiet(page, requests);
      requests.clear();
      page.reload();
      // The mail count is loaded when the page starts, and again when the event stream is ready.
      page.waitForCondition(
          () -> requests.stream().filter(url -> url.endsWith("/mail/count")).count() >= 2);
      waitUntilQuiet(page, requests);
      assertThat(page.locator(".attack-link.solved-true")).hasCount(0);

      // Longer than the 5 seconds the old shell waited between two questions.
      var asked = requests.size();
      page.waitForTimeout(6_000);
      assertThat(requests).hasSize(asked);

      // Answered outside the page, as with curl or ZAP.
      assertThat(page.request().post(webGoatUrl("HttpBasics/attack1"), ANSWER)).isOK();
      assertThat(page.locator(".attack-link.solved-true")).hasText("2");
    }

    /** Waits until the page has asked nothing for a while, at most about 15 seconds. */
    private static void waitUntilQuiet(Page page, List<String> requests) {
      for (int i = 0; i < 10; i++) {
        var asked = requests.size();
        page.waitForTimeout(1_500);
        if (requests.size() == asked) return;
      }
    }

    @Test
    @DisplayName("a tab in the background closes its stream and catches up when it is shown again")
    void backgroundTab(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.resetLesson(HTTP_BASICS);
      shell.open(HTTP_BASICS);
      var page = shell.getPage();
      List<String> streams = new CopyOnWriteArrayList<>();
      List<String> requests = new CopyOnWriteArrayList<>();
      page.onRequest(
          request -> {
            if (request.url().endsWith("/service/events")) streams.add(request.url());
            if (POLLED.matcher(request.url()).matches()) requests.add(request.url());
          });
      waitUntilQuiet(page, requests);
      streams.clear();
      page.reload();
      page.waitForCondition(() -> streams.size() == 1);
      // The lesson has loaded and the stream is ready.
      waitUntilQuiet(page, requests);
      assertThat(page.locator(".attack-link.solved-true")).hasCount(0);

      setHidden(page, true);
      assertThat(page.request().post(webGoatUrl("HttpBasics/attack1"), ANSWER)).isOK();
      // The page no longer listens, so it does not hear about the answer.
      page.waitForTimeout(2_000);
      assertThat(page.locator(".attack-link.solved-true")).hasCount(0);

      setHidden(page, false);
      page.waitForCondition(() -> streams.size() == 2);
      assertThat(page.locator(".attack-link.solved-true")).hasText("2");
    }

    private static void setHidden(Page page, boolean hidden) {
      page.evaluate(
          """
          hidden => {
            Object.defineProperty(document, 'hidden', { configurable: true, get: () => hidden });
            document.dispatchEvent(new Event('visibilitychange'));
          }""",
          hidden);
    }

    @Test
    @DisplayName("new mail and reading it update the mailbox button")
    void mail(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.open(HTTP_BASICS);
      var page = shell.getPage();
      var badge = page.locator("#mailbox-count");

      // Opening the mailbox marks all mail as read.
      assertThat(page.request().get(webGoatUrl("mail"))).isOK();
      assertThat(badge).isHidden();

      var mail =
          RequestOptions.create()
              .setData(
                  Map.of(
                      "recipient", Authentication.getTweety().name(),
                      "sender", "webgoat@webgoat.org",
                      "title", "Live updates",
                      "contents", "Hello"));
      assertThat(page.request().post(webGoatUrl("mail"), mail)).isOK();
      assertThat(badge).hasText("1");

      assertThat(page.request().get(webGoatUrl("mail"))).isOK();
      assertThat(badge).isHidden();
    }

    @Test
    @DisplayName("without server-sent events, for example behind a proxy, the page asks every few seconds")
    void fallBackToPolling(Browser browser) {
      var shell = new ShellPage(Authentication.tweety(browser));
      shell.resetLesson(HTTP_BASICS);
      var page = shell.getPage();
      page.route(
          "**/service/events", route -> route.fulfill(new Route.FulfillOptions().setStatus(404)));
      shell.open(HTTP_BASICS);
      page.reload();
      assertThat(page.locator(".attack-link.solved-true")).hasCount(0);

      assertThat(page.request().post(webGoatUrl("HttpBasics/attack1"), ANSWER)).isOK();

      assertThat(page.locator(".attack-link.solved-true"))
          .hasText("2", new LocatorAssertions.HasTextOptions().setTimeout(15_000));
    }
  }

  @Nested
  @DisplayName("Deliberately vulnerable shell features stay in place")
  class VulnerableFeatures {

    @Test
    @DisplayName("the test route renders its parameter as HTML (DOM-based XSS lesson)")
    void testRouteExecutesScript(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(HTTP_BASICS);
      assertThat(shell.getLessonTitle()).hasText("HTTP Basics");

      shell.openHash("test/%3Cscript%3Ewindow.shellTestRoute%3D42%3C%2Fscript%3E");

      shell.getPage().waitForFunction("() => window.shellTestRoute === 42");
      assertThat(shell.getPage().locator(".lesson-content")).containsText("test:");
    }

    @Test
    @DisplayName("lessons find phoneHome and the outdated jQuery on webgoat.customjs")
    void customJsGlobals(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.open(HTTP_BASICS);
      assertThat(shell.getLessonTitle()).hasText("HTTP Basics");

      Page page = shell.getPage();
      assertThat(page.evaluate("() => typeof webgoat.customjs.phoneHome")).isEqualTo("function");
      assertThat(page.evaluate("() => webgoat.customjs.jqueryVuln.fn.jquery")).isEqualTo("2.1.4");
      assertThat(page.evaluate("() => typeof webgoat.customjs.jqueryVuln.ui.dialog")).isEqualTo("function");
      assertThat(page.evaluate("() => webgoat.customjs.jquery === window.$")).isEqualTo(true);
    }
  }

  @Nested
  @DisplayName("Overviews")
  class Overviews {

    @Test
    @DisplayName("the report card lists the lessons")
    void reportCard(Browser browser) {
      var shell = new ShellPage(Authentication.sylvester(browser));
      shell.openHash("reportCard");

      assertThat(shell.getLessonTitle()).hasText("Report card");
      var report = shell.getPage().locator("#report-card-page");
      assertThat(report).containsText("Total number of lessons");
      assertThat(report.getByRole(AriaRole.CELL, new Locator.GetByRoleOptions().setName("HTTP Basics").setExact(true))).isVisible();
    }

    @ParameterizedTest(name = "{0} of 46 lessons and {1} of 130 assignments")
    @CsvSource({"0, 0, 0, 0", "0, 6, 1, 0", "23, 65, 2, 0", "46, 130, 2, 2"})
    @DisplayName("the totals of solved lessons and assignments turn green")
    void solvedTotals(int lessons, int assignments, int green, int complete, Browser browser)
        throws Exception {
      var shell = new ShellPage(Authentication.sylvester(browser));
      var report =
          """
          {"totalNumberOfLessons":46,"numberOfLessonsSolved":%d,
          "totalNumberOfAssignments":130,"numberOfAssignmentsSolved":%d,"lessonStatistics":[]}
          """
              .formatted(lessons, assignments);
      try (var response =
          shell
              .getPage()
              .route(
                  "**/service/reportcard.mvc",
                  route ->
                      route.fulfill(
                          new Route.FulfillOptions()
                              .setContentType("application/json")
                              .setBody(report)))) {
        shell.openHash("reportCard");
        var totals = shell.getPage().locator(".wg-stat");
        assertThat(totals).hasCount(4);
        assertThat(totals.locator(".wg-stat-value"))
            .hasText(
                new String[] {"46", String.valueOf(lessons), "130", String.valueOf(assignments)});
        assertThat(shell.getPage().locator(".wg-stat-solved")).hasCount(green);
        assertThat(shell.getPage().locator(".wg-stat-complete")).hasCount(complete);
        assertThat(totals.nth(0)).not().hasClass(Pattern.compile("wg-stat-solved"));
        assertThat(totals.nth(2)).not().hasClass(Pattern.compile("wg-stat-solved"));
      }
    }

    @Test
    @DisplayName("the administration panel lists the users")
    void adminPanel(Browser browser) {
      var page = browser.newContext(new Browser.NewContextOptions().setLocale("en-US")).newPage();
      var loginPage = new WebGoatLoginPage(page);
      loginPage.open();
      loginPage.login("webgoat-admin", "webgoat");
      assertThat(loginPage.getSignInButton()).not().isVisible();

      var shell = new ShellPage(page);
      shell.openHash("adminPanel");

      assertThat(shell.getLessonTitle()).hasText("Administration");
      var users = page.locator("#admin-user-table");
      assertThat(users).containsText("webgoat-admin");
      users.getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName("webgoat-admin")).click();
      assertThat(page.locator("#admin-detail-table")).containsText("HTTP Basics");
    }

    @Test
    @DisplayName("an admin downloads a path file that a student then imports")
    void adminExportsPathFile(Browser browser) throws Exception {
      var page = browser.newContext(new Browser.NewContextOptions().setLocale("en-US")).newPage();
      var loginPage = new WebGoatLoginPage(page);
      loginPage.open();
      loginPage.login("webgoat-admin", "webgoat");
      var shell = new ShellPage(page);
      shell.openHash("adminPanel");

      page.locator("#admin-tab-paths").click();
      page.locator("#admin-path-start").selectOption(new SelectOption().setLabel("I build web apps"));
      assertThat(page.locator("#admin-path-title")).hasValue("I build web apps");
      page.locator("#admin-path-title").fill("Team workshop");
      page.getByRole(
              AriaRole.BUTTON,
              new Page.GetByRoleOptions().setName("Remove SQL Injection (intro)").setExact(true))
          .click();
      page.locator("#admin-path-search").fill("XXE");
      page.locator("#admin-path-results [data-lesson='XXE']").click();
      assertThat(page.locator("#admin-path-lessons .wg-builder-title").last()).hasText("XXE");

      var download = page.waitForDownload(() -> page.locator("#admin-path-download").click());

      assertThat(download.suggestedFilename()).isEqualTo("team-workshop.yaml");
      var yaml = Files.readString(download.path(), StandardCharsets.UTF_8);
      assertThat(yaml)
          .contains("title: Team workshop")
          .contains("lessons:\n  - SqlInjectionMitigations")
          .endsWith("  - XXE\n")
          .doesNotContain("- SqlInjection\n");
      assertThat(page.locator("#admin-path-message")).containsText("team-workshop.yaml");
    }

    @Test
    @DisplayName("a path the admin builds from scratch is what a student follows after importing it")
    void adminPathReachesStudent(Browser browser) {
      var page = browser.newContext(new Browser.NewContextOptions().setLocale("en-US")).newPage();
      var loginPage = new WebGoatLoginPage(page);
      loginPage.open();
      loginPage.login("webgoat-admin", "webgoat");
      new ShellPage(page).openHash("adminPanel");
      page.locator("#admin-tab-paths").click();

      page.locator("#admin-path-title").fill("Friday workshop");
      page.locator("#admin-path-description").fill("Tokens first, then the AI lesson.");
      // The search matches lesson titles: lesson id -> what the admin types.
      var searches =
          new String[][] {
            {"JWT", "JWT"}, {"IDOR", "Direct Object"}, {"PromptInjection", "Prompt Injection (MCP)"}
          };
      for (var search : searches) {
        page.locator("#admin-path-search").fill(search[1]);
        page.locator("#admin-path-results [data-lesson='" + search[0] + "']").click();
      }
      page.getByRole(
              AriaRole.BUTTON,
              new Page.GetByRoleOptions()
                  .setName("Move Indirect Prompt Injection (MCP) up")
                  .setExact(true))
          .click();
      var order =
          new String[] {"JWT tokens", "Indirect Prompt Injection (MCP)", "Insecure Direct Object References"};
      assertThat(page.locator("#admin-path-lessons .wg-builder-title")).hasText(order);

      var download = page.waitForDownload(() -> page.locator("#admin-path-download").click());
      assertThat(download.suggestedFilename()).isEqualTo("friday-workshop.yaml");

      var student = new ShellPage(Authentication.newUser(browser));
      org.owasp.webgoat.playwright.webgoat.helpers.Navigation.navigate(
          student.getPage(), webGoatUrl("start.mvc"));
      student.getPage().locator("#choose-path-file").setInputFiles(download.path());

      var card = student.getPage().locator(".wg-pick.selected");
      assertThat(card).containsText("Friday workshop");
      assertThat(card).containsText("Tokens first, then the AI lesson.");
      assertThat(card).containsText("3 lessons");
      student.getPage().locator("#choose-path-start").click();

      assertThat(student.getPage()).hasURL(Pattern.compile("#lesson/JWT\\.lesson$"));
      student.openOverview();
      assertThat(student.pathSwitcher()).containsText("Friday workshop");
      assertThat(student.pathLessons()).hasText(order);

      // The path is stored for the student, so it is still there after a reload.
      student.getPage().reload();
      student.openOverview();
      assertThat(student.pathSwitcher()).containsText("Friday workshop");
      assertThat(student.pathLessons()).hasText(order);
    }

    @Test
    @DisplayName("the admin, who has no progress yet, gets the path picker with every lesson")
    void adminLogsIn(Browser browser) {
      var page = browser.newContext(new Browser.NewContextOptions().setLocale("en-US")).newPage();
      var loginPage = new WebGoatLoginPage(page);
      loginPage.open();
      loginPage.login("webgoat-admin", "webgoat");

      // No test picks a path for the admin, so the start page is the path picker.
      assertThat(page).hasURL(Pattern.compile("#choosePath$"));
      assertThat(page.locator("#pick-first-steps")).containsText("9 lessons");
      assertThat(page.locator("#pick-developer")).containsText("12 lessons");
    }

    @Test
    @DisplayName("when the session has ended, for example after a restart, the shell goes to login")
    void endedSessionGoesToLogin(Browser browser) {
      var shell = new ShellPage(Authentication.newUser(browser));
      shell.open(HTTP_BASICS);
      assertThat(shell.getLessonTitle()).hasText("HTTP Basics");

      shell.getPage().context().clearCookies();
      // Only the hash changes, so the page stays and its next request finds the session gone.
      shell.getPage().evaluate("() => { location.hash = '#reportCard'; }");

      assertThat(shell.getPage()).hasURL(Pattern.compile("/login$"));
    }

    @Test
    @DisplayName("only an admin can make a path file")
    void exportNeedsAdmin(Browser browser) {
      var page = Authentication.tweety(browser);

      assertThat(page.request().get(webGoatUrl("service/admin/lessons")).status()).isEqualTo(403);
      var export =
          page.request()
              .post(
                  webGoatUrl("service/admin/tracks/export"),
                  RequestOptions.create()
                      .setHeader("Content-Type", "application/json")
                      .setData("{\"title\":\"x\",\"lessons\":[\"XXE\"]}"));
      assertThat(export.status()).isEqualTo(403);
    }
  }

  @Test
  @DisplayName("browsers check static files for a newer version and do not reuse old shell scripts")
  void staticFilesAreRevalidated(Browser browser) {
    var page = Authentication.sylvester(browser);
    for (var path : new String[] {"js/main.js", "js/goatApp/app.js", "css/coderay.css"}) {
      var response = page.request().get(webGoatUrl(path));
      assertThat(response.ok()).isTrue();
      assertThat(response.headers().get("cache-control")).isEqualTo("no-cache");
    }

    org.owasp.webgoat.playwright.webgoat.helpers.Navigation.navigate(page, webGoatUrl("start.mvc"));
    assertThat(page.locator("script[src*='js/main.js?v=']")).hasCount(1);
    assertThat(page.locator("script[src*='js/libs/jquery-ui-1.10.4.js?v=']")).hasCount(1);

    // Lesson scripts that changed for jQuery 4
    assertThat(page.request().get(webGoatUrl("JWT.lesson")).text()).contains("jwt-buy.js?v=", "jwt-refresh.js?v=");
    assertThat(page.request().get(webGoatUrl("ClientSideFiltering.lesson")).text())
        .contains("clientSideFilteringFree.js?v=");
  }

  @Test
  @DisplayName("the JWT lesson logs in and stores its tokens when it opens")
  void jwtLessonStoresTokens(Browser browser) {
    var shell = new ShellPage(Authentication.sylvester(browser));
    shell.open(new LessonName("JWT"));

    shell.getPage().waitForFunction("() => localStorage.getItem('access_token') !== null");
    assertThat(shell.getPage().evaluate("() => localStorage.getItem('refresh_token')")).isNotNull();
  }

  @Test
  @DisplayName("a large lesson image stays readable on a wide screen")
  void largeImageIsLimited(Browser browser) {
    var shell = new ShellPage(Authentication.sylvester(browser));
    shell.getPage().setViewportSize(2400, 1200);
    shell.openHash("lesson/JWT.lesson/1");

    var image = shell.getPage().locator("img[src$='jwt_token.png']");
    assertThat(image).isVisible();
    shell.getPage().waitForCondition(() -> image.boundingBox().width > 100);
    assertThat(image.boundingBox().width).isLessThanOrEqualTo(800);
  }

  @Test
  @DisplayName("the lessons about trusting the browser sit in their OWASP Top 10 category")
  void clientSideLessonsInTopTen(Browser browser) {
    var shell = new ShellPage(Authentication.sylvester(browser));
    shell.open(HTTP_BASICS);

    shell.openOverview();
    assertThat(shell.menuCategory("Client side")).hasCount(0);

    assertThat(shell.menuCategory("(A6) Insecure Design").locator(".wg-overview-code")).hasText("A6");
    assertThat(shell.menuLesson("Bypass front-end restrictions")).isVisible();
    assertThat(shell.menuLesson("HTML tampering")).isVisible();

    assertThat(shell.menuLesson("Client side filtering")).isVisible();
  }

  @Test
  @DisplayName("lessons sit where the OWASP Top 10:2025 puts their weakness")
  void owaspTop10Of2025(Browser browser) {
    var shell = new ShellPage(Authentication.sylvester(browser));
    shell.open(HTTP_BASICS);

    shell.openOverview();
    // 2025 merges SSRF into Broken Access Control and lists CSRF, path traversal and open
    // redirect there as well.
    for (var lesson :
        List.of(
            "Server-Side Request Forgery",
            "Cross-Site Request Forgeries",
            "Path traversal",
            "Open Redirect Vulnerabilities")) {
      assertThat(shell.menuLesson(lesson)).isVisible();
    }

    assertThat(shell.menuLesson("Vulnerable Components")).isVisible();

    assertThat(shell.menuLesson("Hijack a session")).isVisible();
    assertThat(shell.menuLesson("Spoofing an Authentication Cookie")).isVisible();

    assertThat(shell.menuCategory("(A10) Mishandling of Exceptional Conditions").locator(".wg-overview-code"))
        .hasText("A10");
    assertThat(shell.menuLesson("HTTP Parameter Pollution")).isVisible();
  }
}
