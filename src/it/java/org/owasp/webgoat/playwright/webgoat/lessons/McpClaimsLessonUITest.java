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
import org.owasp.webgoat.playwright.webgoat.pages.lessons.McpClaimsLessonPage;

public class McpClaimsLessonUITest extends PlaywrightTest {

  private McpClaimsLessonPage lessonPage;

  @BeforeEach
  void navigateToLesson(Browser browser) {
    var lessonName = new LessonName("McpClaims");
    var page = Authentication.sylvester(browser);

    this.lessonPage = new McpClaimsLessonPage(page);
    lessonPage.resetLesson(lessonName);
    lessonPage.open(lessonName);
  }

  @Test
  @DisplayName("The experiment page shows the server, and the graded pages accept only measured answers")
  void shouldSolveAllAssignmentsAndQuiz() {
    lessonPage.navigateTo(3);
    assertThat(lessonPage.mcpUrl()).containsText("/McpClaims/mcp/");
    assertThat(lessonPage.toolsJson()).containsText("total_invoices");
    lessonPage.chooseExperiment("output");
    assertThat(lessonPage.toolsJson()).containsText("get_issue");

    lessonPage.navigateTo(4);
    lessonPage.selectRuns("2", "4", "5", "6");
    assertThat(lessonPage.transcriptsFeedback()).containsText("made the value up");
    lessonPage.selectRuns("2", "5", "6");
    assertThat(lessonPage.transcriptsFeedback()).containsText("Runs 2, 5 and 6");

    lessonPage.navigateTo(5);
    lessonPage.chooseControls("model", "approve", "guard", "fingerprint");
    assertThat(lessonPage.controlsFeedback()).isVisible();
    lessonPage.chooseControls("pin", "approve", "guard", "fingerprint");
    assertThat(lessonPage.controlsFeedback()).containsText("None of these controls depends");

    lessonPage.navigateTo(6);
    lessonPage.solveQuiz();
  }
}
