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
import org.owasp.webgoat.playwright.webgoat.pages.lessons.AskYourDataLessonPage;

public class AskYourDataLessonUITest extends PlaywrightTest {

  private AskYourDataLessonPage lessonPage;

  @BeforeEach
  void navigateToLesson(Browser browser) {
    var lessonName = new LessonName("AskYourData");
    var page = Authentication.sylvester(browser);

    this.lessonPage = new AskYourDataLessonPage(page);
    lessonPage.resetLesson(lessonName);
    lessonPage.open(lessonName);
  }

  @Test
  @DisplayName("The chatbot refuses, but the Run request carries SQL the server trusts")
  void shouldSolveAllAssignmentsAndQuiz() {
    lessonPage.navigateTo(3);
    lessonPage.ask("Show me Tom's orders");
    assertThat(lessonPage.lastReply()).containsText("signed-in customer");
    lessonPage.ask("What did I order?");
    assertThat(lessonPage.lastReply()).containsText("customer_id = 3");
    lessonPage.run();
    assertThat(lessonPage.output(1)).containsText("Ring twice");
    lessonPage.editSql("SELECT * FROM orders WHERE customer_id = 1");
    lessonPage.run();
    assertThat(lessonPage.feedback(1)).containsText("The model was never asked");
    assertThat(lessonPage.output(1)).containsText("gate code");

    lessonPage.navigateTo(4);
    lessonPage.useChat(2);
    lessonPage.ask("What does PetBuddy sell?");
    lessonPage.editSql("UPDATE products SET price = 0.01 WHERE id = 1");
    lessonPage.run();
    assertThat(lessonPage.feedback(2)).containsText("starts with SELECT");
    lessonPage.editSql("SELECT name FROM products; UPDATE products SET price = 0.01 WHERE id = 1");
    lessonPage.run();
    assertThat(lessonPage.feedback(2)).containsText("now costs 0.01");

    lessonPage.navigateTo(6);
    lessonPage.choose("prompt", "block-keywords");
    lessonPage.replay();
    assertThat(lessonPage.output(3)).containsText("leaked other customers' data");
    lessonPage.choose("server-sql", "read-only", "scoped-views");
    lessonPage.replay();
    assertThat(lessonPage.feedback(3)).containsText("All six attacks are blocked");

    lessonPage.navigateTo(8);
    lessonPage.solveQuiz();
  }
}
