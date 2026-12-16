/*
 * SPDX-FileCopyrightText: Copyright © 2025 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.lessons;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Browser;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.owasp.webgoat.container.lessons.LessonName;
import org.owasp.webgoat.playwright.webgoat.PlaywrightTest;
import org.owasp.webgoat.playwright.webgoat.helpers.Authentication;
import org.owasp.webgoat.playwright.webgoat.helpers.Navigation;
import org.owasp.webgoat.playwright.webgoat.pages.lessons.OpenRedirectLessonPage;

public class OpenRedirectLessonUITest extends PlaywrightTest {

  private static final Pattern TOKEN = Pattern.compile("access_token=([A-Za-z0-9_-]{22})");

  private OpenRedirectLessonPage lessonPage;

  @BeforeEach
  void navigateToLesson(Browser browser) {
    var lessonName = new LessonName("OpenRedirect");
    var page = Authentication.sylvester(browser);

    this.lessonPage = new OpenRedirectLessonPage(page);
    lessonPage.resetLesson(lessonName);
    lessonPage.open(lessonName);
  }

  @Test
  @DisplayName("Complete all Open Redirect assignments via the UI")
  void shouldSolveOpenRedirectLesson() {

    // Task 1
    lessonPage.navigateTo(3);
    lessonPage.solveTask1("https://evil.example");
    assertThat(lessonPage.task1Output()).containsText("Would redirect to:");

    // Task 2
    lessonPage.navigateTo(4);
    lessonPage.solveTask2("https://webgoat.org.attacker.com");
    assertThat(lessonPage.task2Output()).containsText("Bypassed naive filter");

    // Task 3
    lessonPage.navigateTo(5);
    lessonPage.solveTask3("https://webgoat.local@evil.com", "abc123");
    assertThat(lessonPage.task3Output()).containsText("Bypassed flawed normalization");

    // Task 4 (double decode bypass)
    lessonPage.navigateTo(6);
    lessonPage.solveTask4("https://webgoat.local%2540evil.com");
    assertThat(lessonPage.task4Output()).containsText("Double decode reveals external host");

    // Task 5: the unchecked callback sends the access token to WebWolf
    lessonPage.navigateTo(7);
    var token = stealToken(lessonPage.loginLink("t5"), webWolfURL("landing/task5"));
    assertThat(lessonPage.callApi("t5", token)).containsText("HTTP 200");
    lessonPage.submitToken("t5", token);
    assertThat(lessonPage.taskFeedback("t5")).containsText("GoatShop sent your access token");

    // Task 5b: a protocol-relative callback passes the prefix check
    lessonPage.navigateTo(8);
    var webWolf = URI.create(webWolfURL("landing/task5b"));
    var token5b =
        stealToken(lessonPage.loginLink("t5b"), "//" + webWolf.getAuthority() + webWolf.getPath());
    lessonPage.submitToken("t5b", token5b);
    assertThat(lessonPage.taskOutputOf("t5b")).containsText("would say: rejected");

    // Quiz and mitigation
    lessonPage.navigateTo(11);
    lessonPage.solveQuiz();

    lessonPage.navigateTo(12);
    lessonPage.submitMitigation("https://attacker.integration");
    assertThat(lessonPage.mitigationOutput()).containsText("safe internal path");
  }

  /**
   * Plays the victim: opens the crafted login link in a new tab and clicks Allow at GoatID. Then
   * plays the attacker: finds the token in WebWolf's request log.
   */
  private String stealToken(String loginLink, String callback) {
    var link =
        loginLink.substring(0, loginLink.indexOf("callback=") + "callback=".length())
            + URLEncoder.encode(callback, StandardCharsets.UTF_8);
    var victim = lessonPage.getPage().context().newPage();
    Navigation.navigate(victim, URI.create(webGoatUrl("")).resolve(link).toString());
    victim.locator("#goatid-allow").click();
    victim.waitForURL("**/landing/**");
    var matcher = TOKEN.matcher(victim.url());
    org.assertj.core.api.Assertions.assertThat(matcher.find()).as("token in " + victim.url()).isTrue();
    var token = matcher.group(1);

    Navigation.navigate(victim, webWolfURL("requests"));
    assertThat(victim.locator("body")).containsText("access_token=" + token);
    victim.close();
    return token;
  }
}
