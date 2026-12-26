/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.playwright.webgoat.pages.lessons;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

public class RevokedRoleLessonPage extends LessonPage {

  public RevokedRoleLessonPage(Page page) {
    super(page);
  }

  /** One of the two back offices, "refresh" or "login". */
  public Locator lab(String name) {
    return getPage().locator("#rr-" + name + "-lab");
  }

  /** Clicks a button of the back office and waits for its message. */
  public void act(String lab, String action, String message) {
    lab(lab).locator("[data-action='" + action + "']").click();
    lab(lab)
        .locator(".rr-message")
        .filter(new Locator.FilterOptions().setHasText(message))
        .waitFor();
  }

  public Locator directoryRoles(String lab) {
    return lab(lab).locator(".rr-roles");
  }

  public Locator tokenClaims(String lab) {
    return lab(lab).locator(".rr-claims");
  }

  public void approveRefund(String lab) {
    lab(lab).locator("button[type='submit']").click();
  }

  public Locator refundFeedback(String lab) {
    return lab(lab).locator(".attack-feedback");
  }

  public void fix(String refresh, String login, String lifetime) {
    getPage().locator("#rr-fix-refresh").selectOption(refresh);
    getPage().locator("#rr-fix-login").selectOption(login);
    getPage().locator("#rr-fix-lifetime").selectOption(lifetime);
    getPage().locator("#rr-fix-form button[type='submit']").click();
  }

  public Locator fixFeedback() {
    return getPage().locator("#rr-fix-form ~ .attack-feedback");
  }

  public Locator fixOutput() {
    return getPage().locator("#rr-fix-form ~ .attack-output");
  }

  public void contractTest(String firstLogin, String routes, String assertion, String control) {
    getPage().locator("#rr-test-first").selectOption(firstLogin);
    getPage().locator("#rr-test-routes").selectOption(routes);
    getPage().locator("#rr-test-assertion").selectOption(assertion);
    getPage().locator("#rr-test-control").selectOption(control);
    getPage().locator("#rr-test-form button[type='submit']").click();
  }

  public Locator contractTestCode() {
    return getPage().locator("#rr-test-code");
  }

  public Locator contractTestFeedback() {
    return getPage().locator("#rr-test-form ~ .attack-feedback");
  }

  public Locator contractTestOutput() {
    return getPage().locator("#rr-test-form ~ .attack-output");
  }
}
