/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.pages.lessons;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

public class AccountMixupLessonPage extends LessonPage {

  /** The browser of assignment 1, where Jerry is still signed in to Tracker. */
  public static final String SHARED_LAPTOP = "#am-shared";

  /** The browser of assignment 2. */
  public static final String OWN_BROWSER = "#am-own";

  public AccountMixupLessonPage(Page page) {
    super(page);
  }

  /** Clicks through the connect flow and returns the link back to GoatDesk, without opening it. */
  public String approve(String browser) {
    getPage().locator(browser + " .am-connect").click();
    getPage().locator(browser + " .am-allow").click();
    return getPage().locator(browser + " .am-return").getAttribute("href");
  }

  public String returnToGoatDesk(String browser) {
    getPage().locator(browser + " .am-return").click();
    return getPage().locator(browser + " .am-token").textContent();
  }

  public void callMe(String token) {
    getPage().locator("#am-me-token").fill(token);
    getPage().locator("#am-call-me").click();
  }

  public Locator meResponse() {
    return getPage().locator("#am-me-response");
  }

  public void submitAccountId(String accountId) {
    getPage().locator("#am-account-id").fill(accountId);
    submit("#am-account-form");
  }

  public void sendToTom(String link) {
    getPage().locator("#am-link").fill(link);
    getPage().locator("#am-send").click();
  }

  public Locator tomsResponse() {
    return getPage().locator("#am-tom-response");
  }

  public Locator showIssues() {
    getPage().locator("#am-load-issues").click();
    return getPage().locator("#am-issues");
  }

  public void submitTicketCode(String code) {
    getPage().locator("#am-ticket-code").fill(code);
    submit("#am-ticket-form");
  }

  public void deleteIssue(String issue, boolean sendSession, String token) {
    getPage().locator("#am-issue").selectOption(issue);
    getPage().locator("#am-session").setChecked(sendSession);
    getPage().locator("#am-delete-token").fill(token);
    submit("#am-delete-form");
  }

  public void choosePolicy(String state, String linking, String merging) {
    getPage().locator("#am-policy-form input[value='" + state + "']").check();
    getPage().locator("#am-policy-form input[value='" + linking + "']").check();
    getPage().locator("#am-policy-form input[value='" + merging + "']").check();
    submit("#am-policy-form");
  }

  public Locator feedback(String form) {
    return getPage().locator(form + " ~ .attack-feedback");
  }

  public Locator output(String form) {
    return getPage().locator(form + " ~ .attack-output");
  }

  public void solveQuiz() {
    var page = getPage();
    var answers = new int[] {1, 3, 0, 2, 1};
    page.waitForSelector("[data-quiz] input[name='question_0_solution']");
    for (int i = 0; i < answers.length; i++) {
      page.locator(
              ".quiz_question[data-question='%d'] input[value='%d']".formatted(i, answers[i]))
          .check();
    }
    page.locator("#quiz-form input[type='SUBMIT']").click();
    page.waitForSelector("[data-quiz] .quiz_question.correct:nth-of-type(5)");
  }

  private void submit(String form) {
    getPage().locator(form + " button[type='submit']").click();
  }
}
