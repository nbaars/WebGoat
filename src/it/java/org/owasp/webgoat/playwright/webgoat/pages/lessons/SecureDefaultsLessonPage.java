/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.pages.lessons;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import java.util.List;

public class SecureDefaultsLessonPage extends LessonPage {

  public SecureDefaultsLessonPage(Page page) {
    super(page);
  }

  /** The file URL of the deploy token, once the page has loaded it. */
  public String tokenLocation() {
    var location = getPage().locator("#sd-token-location");
    getPage()
        .waitForFunction(
            "() => document.getElementById('sd-token-location').textContent.startsWith('file:')");
    return location.textContent().trim();
  }

  public void importXml(String xml) {
    getPage().locator("#sd-xml").fill(xml);
    getPage().locator("#sd-xml-form button[type='submit']").click();
  }

  public Locator xmlFeedback() {
    return getPage().locator("#sd-xml-form ~ .attack-feedback");
  }

  public Locator xmlOutput() {
    return getPage().locator("#sd-xml-form ~ .attack-output");
  }

  public void chooseMappers(String... mappers) {
    var choices = getPage().locator("#sd-mappers-form input[name='mappers']");
    for (var choice : choices.all()) {
      choice.setChecked(List.of(mappers).contains(choice.getAttribute("value")));
    }
    getPage().locator("#sd-mappers-form button[type='submit']").click();
  }

  public Locator mappersFeedback() {
    return getPage().locator("#sd-mappers-form ~ .attack-feedback");
  }

  public Locator mappersOutput() {
    return getPage().locator("#sd-mappers-form ~ .attack-output");
  }

  public void importYaml(String yaml) {
    getPage().locator("#sd-yaml-import").fill(yaml);
    getPage().locator("#sd-yaml-import-form button[type='submit']").click();
  }

  public Locator yamlImportFeedback() {
    return getPage().locator("#sd-yaml-import-form ~ .attack-feedback");
  }

  public void previewYaml(String yaml) {
    getPage().locator("#sd-yaml-preview").fill(yaml);
    getPage().locator("#sd-yaml-preview-form button[type='submit']").click();
  }

  public Locator previewFeedback() {
    return getPage().locator("#sd-yaml-preview-form ~ .attack-feedback");
  }

  public Locator previewOutput() {
    return getPage().locator("#sd-yaml-preview-form ~ .attack-output");
  }

  public void sendApiRequest(String path) {
    getPage().locator("#sd-path").fill(path);
    getPage().locator("#sd-chains-form button[type='submit']").click();
  }

  public Locator apiFeedback() {
    return getPage().locator("#sd-chains-form ~ .attack-feedback");
  }

  public Locator apiOutput() {
    return getPage().locator("#sd-chains-form ~ .attack-output");
  }

  public void applyOrder(String publicApi, String adminApi) {
    getPage().locator("#sd-public-order").fill(publicApi);
    getPage().locator("#sd-admin-order").fill(adminApi);
    getPage().locator("#sd-order-form button[type='submit']").click();
  }

  public void addChainForEverythingElse() {
    getPage().locator("#sd-everything-else").check();
  }

  public Locator orderFeedback() {
    return getPage().locator("#sd-order-form ~ .attack-feedback");
  }

  public Locator copyPromptButtons() {
    return getPage().locator(".lesson-page-wrapper:visible .sd-prompt .sd-copy");
  }

  public void solveQuiz() {
    Page page = getPage();
    page.waitForSelector("[data-quiz] input[name='question_0_solution']");
    String[] answers = {"2", "0", "3", "1", "2"};
    for (int i = 0; i < answers.length; i++) {
      page.locator(".quiz_question[data-question='%d'] input[value='%s']".formatted(i, answers[i]))
          .check();
    }
    page.locator("#quiz-form input[type='SUBMIT']").click();
    page.waitForSelector("[data-quiz] .quiz_question.correct:nth-of-type(5)");
  }
}
