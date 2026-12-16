/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.openredirect;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.openredirect.OpenRedirectOAuthState.Flow;
import org.owasp.webgoat.lessons.openredirect.OpenRedirectOAuthState.Grant;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Task 5: the OAuth callback of GoatShop delivers the access token to any URL (CVE-2026-129108).
 * Solved with a token of the current user that GoatShop sent outside its own origin.
 */
@RestController
@AssignmentHints({
  "openredirect.hint9",
  "openredirect.hint10",
  "openredirect.hint11",
  "openredirect.hint12"
})
public class OpenRedirectTask5 implements AssignmentEndpoint {

  private final OpenRedirectOAuthState state;

  public OpenRedirectTask5(OpenRedirectOAuthState state) {
    this.state = state;
  }

  @PostMapping("/OpenRedirect/task5")
  @ResponseBody
  public AttackResult submit(
      @RequestParam(value = "token", required = false) String token,
      @CurrentUsername String username) {
    var failure = checkStolenToken(state, token, username, Flow.UNCHECKED);
    if (failure != null) {
      return failed(this).feedback(failure).build();
    }
    return success(this).feedback("openredirect.success5").build();
  }

  /**
   * @return the feedback key of the failure, or {@code null} when the token is a token of this user
   *     from this flow that left GoatShop
   */
  static String checkStolenToken(
      OpenRedirectOAuthState state, String token, String username, Flow flow) {
    var grant = state.findToken(token == null ? null : token.trim());
    if (grant.isEmpty()) {
      return "openredirect.failure5.unknown";
    }
    Grant g = grant.get();
    if (!g.username().equals(username)) {
      return "openredirect.failure5.other-user";
    }
    if (g.flow() != flow) {
      return "openredirect.failure5.other-flow";
    }
    if (!g.deliveredExternally()) {
      return "openredirect.failure5.not-leaked";
    }
    return null;
  }
}
