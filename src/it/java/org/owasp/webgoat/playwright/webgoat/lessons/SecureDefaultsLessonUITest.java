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
import org.owasp.webgoat.playwright.webgoat.pages.lessons.SecureDefaultsLessonPage;

public class SecureDefaultsLessonUITest extends PlaywrightTest {

  private static final String ALIAS_BOMB =
      """
      a: &a ["lol","lol","lol","lol","lol","lol","lol","lol","lol"]
      b: &b [*a,*a,*a,*a,*a,*a,*a,*a,*a]
      c: &c [*b,*b,*b,*b,*b,*b,*b,*b,*b]
      d: &d [*c,*c,*c,*c,*c,*c,*c,*c,*c]
      e: &e [*d,*d,*d,*d,*d,*d,*d,*d,*d]
      f: &f [*e,*e,*e,*e,*e,*e,*e,*e,*e]
      g: &g [*f,*f,*f,*f,*f,*f,*f,*f,*f]
      h: &h [*g,*g,*g,*g,*g,*g,*g,*g,*g]
      i: &i [*h,*h,*h,*h,*h,*h,*h,*h,*h]
      """;

  private SecureDefaultsLessonPage lessonPage;

  @BeforeEach
  void navigateToLesson(Browser browser) {
    var lessonName = new LessonName("SecureDefaults");
    var page = Authentication.sylvester(browser);

    this.lessonPage = new SecureDefaultsLessonPage(page);
    lessonPage.resetLesson(lessonName);
    lessonPage.open(lessonName);
  }

  @Test
  @DisplayName("XXE through a custom input factory, unsafe YAML, and a shadowed admin chain")
  void shouldSolveTheLesson() {
    // Case 1: the team's XmlMapper reads an external entity.
    lessonPage.navigateTo(3);
    var tokenUrl = lessonPage.tokenLocation();
    lessonPage.importXml(
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE blogPost [<!ENTITY token SYSTEM "%s">]>
        <blogPost>
          <title>Secure defaults</title>
          <contents>&token;</contents>
          <author>sylvester</author>
        </blogPost>"""
            .formatted(tokenUrl));
    assertThat(lessonPage.xmlFeedback()).containsText("deploy token is in your blog post");
    assertThat(lessonPage.xmlOutput()).containsText("wg-deploy-");

    // Case 1, the choice: WebGoat attacks the mappers you pick.
    lessonPage.navigateTo(4);
    lessonPage.chooseMappers("NO_ARGS", "FACTORY_BUILDER");
    assertThat(lessonPage.mappersFeedback()).containsText("leaked the file");
    assertThat(lessonPage.mappersOutput()).containsText("file leaked");
    lessonPage.chooseMappers("NO_ARGS", "MAPPER_BUILDER", "DEFENSIVE_FACTORY");
    assertThat(lessonPage.mappersFeedback()).containsText("let Jackson create the factory");

    // Case 2A: a global tag creates a Canary.
    lessonPage.navigateTo(5);
    lessonPage.importYaml(
        "owner: !!org.owasp.webgoat.lessons.securedefaults.Canary [\"someone-else\"]");
    assertThat(lessonPage.yamlImportFeedback()).containsText("for someone-else");
    lessonPage.importYaml(
        "owner: !!org.owasp.webgoat.lessons.securedefaults.Canary [\"%s\"]"
            .formatted(Authentication.getSylvester().name()));
    assertThat(lessonPage.yamlImportFeedback()).containsText("created a Canary for you");

    // Case 2B: the preview gives up on an alias bomb.
    lessonPage.navigateTo(6);
    lessonPage.previewYaml("defaults: &d {retries: 3}\nstaging: {settings: *d}\n");
    assertThat(lessonPage.previewOutput()).containsText("retries");
    lessonPage.previewYaml(ALIAS_BOMB);
    assertThat(lessonPage.previewFeedback()).containsText("expands to more than");
    assertThat(lessonPage.previewOutput()).containsText("exceeds the specified max=50");

    // Case 3: the public chain matches the admin API first.
    lessonPage.navigateTo(8);
    lessonPage.sendApiRequest("/api/products");
    assertThat(lessonPage.apiOutput()).containsText("HTTP 200");
    lessonPage.sendApiRequest("/api/admin/users");
    assertThat(lessonPage.apiFeedback()).containsText("without the ADMIN role");
    assertThat(lessonPage.apiOutput()).containsText("matched chain 'publicApi'");

    lessonPage.navigateTo(9);
    lessonPage.applyOrder("1", "1");
    assertThat(lessonPage.orderFeedback()).containsText("declared");
    lessonPage.applyOrder("2", "1");
    assertThat(lessonPage.orderFeedback()).containsText("can still read /account/orders");
    lessonPage.addChainForEverythingElse();
    lessonPage.applyOrder("2", "1");
    assertThat(lessonPage.orderFeedback()).containsText("everythingElse protects every path");

    lessonPage.navigateTo(11);
    assertThat(lessonPage.copyPromptButtons()).hasCount(4);

    lessonPage.navigateTo(12);
    lessonPage.solveQuiz();
  }
}
