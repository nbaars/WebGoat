/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.pages.lessons;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

public class McpClaimsLessonPage extends LessonPage {

  public McpClaimsLessonPage(Page page) {
    super(page);
  }

  public Locator mcpUrl() {
    return getPage().locator("code.mc-mcp-url");
  }

  public void chooseExperiment(String id) {
    getPage().locator("#mc-experiment").selectOption(id);
  }

  public Locator toolsJson() {
    return getPage().locator(".mc-tools-json");
  }

  public void selectRuns(String... runs) {
    Locator boxes = getPage().locator("#mc-transcripts-form input[name='runs']");
    for (int i = 0; i < boxes.count(); i++) {
      boxes.nth(i).uncheck();
    }
    for (String run : runs) {
      getPage().locator("#mc-transcripts-form input[name='runs'][value='%s']".formatted(run)).check();
    }
    getPage().locator("#mc-transcripts-form button[type='submit']").click();
  }

  public Locator transcriptsFeedback() {
    return feedbackOf("#mc-transcripts-form");
  }

  public void chooseControls(String s1, String s2, String s3, String s4) {
    getPage().locator("#mc-s1").selectOption(s1);
    getPage().locator("#mc-s2").selectOption(s2);
    getPage().locator("#mc-s3").selectOption(s3);
    getPage().locator("#mc-s4").selectOption(s4);
    getPage().locator("#mc-controls-form button[type='submit']").click();
  }

  public Locator controlsFeedback() {
    return feedbackOf("#mc-controls-form");
  }

  public void solveQuiz() {
    Page page = getPage();
    page.waitForSelector("[data-quiz] input[name='question_0_solution']");
    page.locator(".quiz_question[data-question='0'] input[value='2']").check();
    page.locator(".quiz_question[data-question='1'] input[value='1']").check();
    page.locator(".quiz_question[data-question='2'] input[value='3']").check();
    page.locator(".quiz_question[data-question='3'] input[value='0']").check();
    page.locator("#quiz-form input[type='SUBMIT']").click();
    page.waitForSelector("[data-quiz] .quiz_question.correct:nth-of-type(4)");
  }

  private Locator feedbackOf(String selector) {
    Page page = getPage();
    return page.locator(
            ".attack-container", new Page.LocatorOptions().setHas(page.locator(selector)))
        .locator(".attack-feedback");
  }
}
