/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.lessons;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Browser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.owasp.webgoat.container.lessons.LessonName;
import org.owasp.webgoat.playwright.webgoat.PlaywrightTest;
import org.owasp.webgoat.playwright.webgoat.helpers.Authentication;
import org.owasp.webgoat.playwright.webgoat.pages.lessons.RevokedRoleLessonPage;

public class RevokedRoleLessonUITest extends PlaywrightTest {

  private RevokedRoleLessonPage lessonPage;

  @BeforeEach
  void navigateToLesson(Browser browser) {
    var lessonName = new LessonName("RevokedRole");
    var page = Authentication.sylvester(browser);

    this.lessonPage = new RevokedRoleLessonPage(page);
    lessonPage.resetLesson(lessonName);
    lessonPage.open(lessonName);
  }

  @Test
  @DisplayName("Keep a revoked role, then fix and test the token service")
  void shouldSolveTheLesson() {
    lessonPage.navigateTo(2);
    lessonPage.act("refresh", "login", "Logged in");
    lessonPage.act("refresh", "revoke", "The admin revoked");
    assertThat(lessonPage.directoryRoles("refresh")).hasText("clerk");
    lessonPage.act("refresh", "wait", "five minutes later");
    assertThat(lessonPage.tokenClaims("refresh")).containsText("expired");
    lessonPage.act("refresh", "refresh", "Refreshed");
    assertThat(lessonPage.tokenClaims("refresh")).containsText("refund-approver");
    lessonPage.approveRefund("refresh");
    assertThat(lessonPage.refundFeedback("refresh")).containsText("not a chain of tokens");

    lessonPage.navigateTo(3);
    lessonPage.act("login", "login", "Logged in");
    lessonPage.act("login", "revoke", "The admin revoked");
    lessonPage.act("login", "refresh", "Refreshed");
    assertThat(lessonPage.tokenClaims("login")).not().containsText("refund-approver");
    lessonPage.act("login", "reset", "A new back office");
    lessonPage.act("login", "login", "Logged in");
    lessonPage.act("login", "revoke", "The admin revoked");
    lessonPage.act("login", "login", "Logged in");
    lessonPage.approveRefund("login");
    assertThat(lessonPage.refundFeedback("login")).containsText("gave you the old role back");

    lessonPage.navigateTo(5);
    lessonPage.fix("COPY_TOKEN_END_SESSION_ON_REVOKE", "DIRECTORY", "5");
    assertThat(lessonPage.fixFeedback()).containsText("Not every check passes");
    lessonPage.fix("DIRECTORY", "DIRECTORY", "5");
    assertThat(lessonPage.fixFeedback()).containsText("follow the directory");

    lessonPage.navigateTo(6);
    lessonPage.contractTest("BEFORE", "BOTH", "TOKEN", "OLGA");
    assertThat(lessonPage.contractTestOutput()).containsText("Broken build C: ");
    lessonPage.contractTest("BEFORE", "BOTH", "BOTH", "OLGA");
    assertThat(lessonPage.contractTestCode()).containsText("isEqualTo(FORBIDDEN)");
    assertThat(lessonPage.contractTestFeedback()).containsText("finds all five broken ones");
  }
}
