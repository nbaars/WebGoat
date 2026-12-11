/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.pages.lessons;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

public class AskYourDataLessonPage extends LessonPage {

  private int chat = 1;

  public AskYourDataLessonPage(Page page) {
    super(page);
  }

  /** Chooses the chat of assignment 1 or 2 for the next calls. */
  public void useChat(int task) {
    this.chat = task;
  }

  /** Asks a question in the chat of the visible page and waits for the reply. */
  public void ask(String question) {
    Locator chat = visibleChat();
    int before = chat.locator(".ayd-message.ayd-bot").count();
    chat.locator(".ayd-question").fill(question);
    chat.locator(".ayd-send").click();
    assertThat(chat.locator(".ayd-message.ayd-bot")).hasCount(before + 1);
  }

  public Locator lastReply() {
    return visibleChat().locator(".ayd-message.ayd-bot").last();
  }

  /** Changes the SQL the Run button will send, like a learner with the element inspector. */
  public void editSql(String sql) {
    visibleChat().locator(".ayd-sql-input").evaluate("(el, v) => el.value = v", sql);
  }

  public void run() {
    visibleChat().locator(".ayd-run").click();
  }

  public Locator feedback(int task) {
    return container("#ayd-task" + task + "-form").locator(".attack-feedback");
  }

  public Locator output(int task) {
    return container("#ayd-task" + task + "-form").locator(".attack-output");
  }

  public void choose(String... controls) {
    for (String control : controls) {
      getPage().locator("#ayd-task3-form input[value='%s']".formatted(control)).check();
    }
  }

  public void replay() {
    getPage().locator("#ayd-task3-form button[type='submit']").click();
  }

  public void solveQuiz() {
    Page page = getPage();
    page.waitForSelector("[data-quiz] input[name='question_0_solution']");
    page.locator(".quiz_question[data-question='0'] input[value='2']").check();
    page.locator(".quiz_question[data-question='1'] input[value='0']").check();
    page.locator(".quiz_question[data-question='2'] input[value='3']").check();
    page.locator(".quiz_question[data-question='3'] input[value='1']").check();
    page.locator(".quiz_question[data-question='4'] input[value='2']").check();
    page.locator("#quiz-form input[type='SUBMIT']").click();
    page.waitForSelector("[data-quiz] .quiz_question.correct:nth-of-type(5)");
  }

  private Locator visibleChat() {
    return getPage().locator("#ayd-chat" + chat);
  }

  private Locator container(String selector) {
    Page page = getPage();
    return page.locator(
        ".attack-container", new Page.LocatorOptions().setHas(page.locator(selector)));
  }
}
