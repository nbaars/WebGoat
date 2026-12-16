/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.openredirect;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.Set;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.openredirect.OpenRedirectOAuthState.Flow;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Task 5b: GoatShop "fixed" the callback with a prefix check. Solved with a token of the current
 * user that the prefix-checked login sent outside GoatShop's origin. The output shows how the real
 * fix, an exact origin allow-list, judges the same callback.
 */
@RestController
@AssignmentHints({"openredirect.hint13", "openredirect.hint14", "openredirect.hint15"})
public class OpenRedirectTask5b implements AssignmentEndpoint {

  private final OpenRedirectOAuthState state;

  public OpenRedirectTask5b(OpenRedirectOAuthState state) {
    this.state = state;
  }

  @PostMapping("/OpenRedirect/task5b")
  @ResponseBody
  public AttackResult submit(
      @RequestParam(value = "token", required = false) String token,
      @CurrentUsername String username) {
    var failure = OpenRedirectTask5.checkStolenToken(state, token, username, Flow.PREFIX_CHECK);
    if (failure != null) {
      return failed(this).feedback(failure).build();
    }
    var callback = state.findToken(token.trim()).orElseThrow().callback();
    var origin = OpenRedirectCallbacks.origin(OpenRedirectOAuthFlow.goatShopOrigin());
    var verdict =
        OpenRedirectCallbacks.rejectReason(callback, Set.of(origin))
            .map(reason -> "rejected: " + reason)
            .orElse("allowed");
    return success(this)
        .feedback("openredirect.success5b")
        .output(
            "Your callback: "
                + escape(callback)
                + "<br>An exact allow-list (allowedCallbackOrigins = ["
                + escape(origin)
                + "]) would say: "
                + escape(verdict))
        .build();
  }

  private static String escape(String s) {
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }
}
