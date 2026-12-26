/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.lessons;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.owasp.webgoat.playwright.webgoat.pages.lessons.AccountMixupLessonPage.OWN_BROWSER;
import static org.owasp.webgoat.playwright.webgoat.pages.lessons.AccountMixupLessonPage.SHARED_LAPTOP;

import com.microsoft.playwright.Browser;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.owasp.webgoat.container.lessons.LessonName;
import org.owasp.webgoat.playwright.webgoat.PlaywrightTest;
import org.owasp.webgoat.playwright.webgoat.helpers.Authentication;
import org.owasp.webgoat.playwright.webgoat.pages.lessons.AccountMixupLessonPage;

public class AccountMixupLessonUITest extends PlaywrightTest {

  private AccountMixupLessonPage lessonPage;

  @BeforeEach
  void navigateToLesson(Browser browser) {
    var lessonName = new LessonName("AccountMixup");
    var page = Authentication.sylvester(browser);

    this.lessonPage = new AccountMixupLessonPage(page);
    lessonPage.resetLesson(lessonName);
    lessonPage.open(lessonName);
  }

  @Test
  @DisplayName("Mix up accounts by accident, by force and in one request, then bind them")
  void shouldSolveTheLesson() {
    lessonPage.navigateTo(2);
    lessonPage.approve(SHARED_LAPTOP);
    var jerrysToken = lessonPage.returnToGoatDesk(SHARED_LAPTOP);
    lessonPage.callMe(jerrysToken);
    assertThat(lessonPage.meResponse()).containsText("Jerry");
    lessonPage.submitAccountId(find("acc-\\w+", lessonPage.meResponse().textContent()));
    assertThat(lessonPage.feedback("#am-account-form")).containsText("That is Jerry's account");

    lessonPage.navigateTo(4);
    lessonPage.sendToTom(lessonPage.approve(OWN_BROWSER));
    assertThat(lessonPage.tomsResponse()).containsText("Tracker connected");
    var issues = lessonPage.showIssues();
    assertThat(issues).containsText("[Confidential]");
    lessonPage.submitTicketCode(find("PAY-\\w+", issues.textContent()));
    assertThat(lessonPage.feedback("#am-ticket-form")).containsText("You read Tom's");

    lessonPage.navigateTo(5);
    lessonPage.deleteIssue("TRK-207", true, "");
    assertThat(lessonPage.output("#am-delete-form")).containsText("HTTP 403");
    lessonPage.deleteIssue("TRK-207", false, jerrysToken);
    assertThat(lessonPage.output("#am-delete-form")).containsText("missing right issue:delete");
    lessonPage.deleteIssue("TRK-207", true, jerrysToken);
    assertThat(lessonPage.output("#am-delete-form")).containsText("HTTP 200");

    lessonPage.navigateTo(6);
    lessonPage.choosePolicy("same_session", "same_email", "same_user");
    assertThat(lessonPage.output("#am-policy-form")).containsText("Tom is locked out");
    lessonPage.choosePolicy("same_session", "confirm", "same_user");
    assertThat(lessonPage.feedback("#am-policy-form")).containsText("All five cases behave");

    lessonPage.navigateTo(8);
    lessonPage.solveQuiz();
  }

  private static String find(String regex, String text) {
    var matcher = Pattern.compile(regex).matcher(text);
    if (!matcher.find()) {
      throw new AssertionError("No match for " + regex + " in: " + text);
    }
    return matcher.group();
  }
}
