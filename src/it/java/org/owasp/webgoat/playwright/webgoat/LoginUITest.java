/*
 * SPDX-FileCopyrightText: Copyright © 2025 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.owasp.webgoat.playwright.webgoat.helpers.Authentication;
import org.owasp.webgoat.playwright.webgoat.pages.ShellPage;
import org.owasp.webgoat.playwright.webgoat.pages.WebGoatLoginPage;
import org.owasp.webgoat.playwright.webgoat.helpers.Navigation;

class LoginUITest extends PlaywrightTest {

  @Test
  void loginLogout(Browser browser) {
    var page = Authentication.tweety(browser);
    var loginPage = new WebGoatLoginPage(page);
    loginPage.open();
    loginPage.login(Authentication.getTweety().name(), Authentication.getTweety().password());
    // The shell puts the start page in the address when it starts. In WebKit that change cancels
    // a logout that was already under way, so log out after it.
    assertThat(page).hasURL(Pattern.compile("#overview$"));

    // logout
    page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("User menu")).click();
    page.getByRole(AriaRole.MENUITEM, new Page.GetByRoleOptions().setName("Logout")).click();

    assertThat(loginPage.getSignInButton()).isVisible();
  }

  @Test
  @DisplayName("after login the requested lesson page opens, also after a wrong password")
  void loginOpensRequestedPage(Browser browser) {
    var page = openLoggedOut(browser, "start.mvc?username=test1234#lesson/JWT.lesson/12");
    var loginPage = new WebGoatLoginPage(page);
    assertThat(loginPage.getSignInButton()).isVisible();

    loginPage.login(Authentication.getTweety().name(), "wrong");
    assertThat(page.getByRole(AriaRole.ALERT)).isVisible();
    loginPage.login(Authentication.getTweety().name(), Authentication.getTweety().password());

    var shell = new ShellPage(page);
    assertThat(shell.getLessonTitle()).hasText("JWT tokens");
    assertThat(shell.currentPageLink()).hasText("13");
  }

  @ParameterizedTest
  @ValueSource(strings = {"login", "start.mvc", "start.mvc#unknown"})
  @DisplayName("without a requested page the lesson overview opens after login")
  void loginOpensOverview(String path, Browser browser) {
    var page = openLoggedOut(browser, path);
    new WebGoatLoginPage(page)
        .login(Authentication.getTweety().name(), Authentication.getTweety().password());

    assertThat(page).hasURL(Pattern.compile("#overview$"));
    assertThat(new ShellPage(page).menuLesson("HTTP Basics")).isVisible();
  }

  @Test
  @DisplayName("the vulnerable test route is not opened by logging in")
  void loginDoesNotOpenTestRoute(Browser browser) {
    var page =
        openLoggedOut(browser, "start.mvc#test/%3Cscript%3Ewindow.afterLogin%3D1%3C%2Fscript%3E");
    new WebGoatLoginPage(page)
        .login(Authentication.getTweety().name(), Authentication.getTweety().password());

    assertThat(new ShellPage(page).menuLesson("HTTP Basics")).isVisible();
    assertThat(page.evaluate("() => window.afterLogin === undefined")).isEqualTo(true);
  }

  private Page openLoggedOut(Browser browser, String path) {
    Authentication.tweety(browser).context().close(); // makes sure the user exists
    var page = browser.newContext(new Browser.NewContextOptions().setLocale("en-US")).newPage();
    Navigation.navigate(page, webGoatUrl(path));
    return page;
  }
}
