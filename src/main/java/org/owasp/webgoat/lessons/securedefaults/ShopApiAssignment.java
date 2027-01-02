/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;
import static org.springframework.web.util.HtmlUtils.htmlEscape;

import jakarta.servlet.http.HttpServletRequest;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Case 3: the shop's API console. The learner is a customer without ADMIN and asks for the admin
 * user list; the public API chain matches first and lets the request through.
 */
@RestController
@AssignmentHints({
  "securedefaults.chains.hint1",
  "securedefaults.chains.hint2",
  "securedefaults.chains.hint3"
})
public class ShopApiAssignment implements AssignmentEndpoint {

  @PostMapping("/SecureDefaults/chains/request")
  public AttackResult request(
      HttpServletRequest servletRequest,
      @RequestParam(value = "path", defaultValue = "") String rawPath) {
    var normalized = ShopApi.normalize(rawPath.trim());
    if (normalized.isEmpty()) {
      return failed(this).feedback("securedefaults.chains.bad-path").build();
    }
    var path = normalized.get();
    var decision = ShopChains.production().handle(servletRequest, path, ShopChains.Caller.CUSTOMER);
    var trace = new StringBuilder("<pre>GET ").append(htmlEscape(path)).append("<br>");
    decision
        .chain()
        .ifPresentOrElse(
            chain ->
                trace
                    .append("  matched chain '")
                    .append(chain.bean())
                    .append("' ")
                    .append(chain.annotation())
                    .append(" securityMatcher(\"")
                    .append(chain.pattern())
                    .append("\") -> ")
                    .append(chain.rule().code())
                    .append("<br>"),
            () -> trace.append("  no chain matched: Spring Security does not see this request<br>"));
    var body = ShopApi.body(path);
    int status = decision.status() == 200 && body.isEmpty() ? 404 : decision.status();
    trace.append("HTTP ").append(status).append("<br>");
    if (status == 200) {
      trace.append(htmlEscape(body.orElseThrow())).append("<br>");
    }
    trace.append("</pre>");

    if (status == 200 && ShopApi.ADMIN_USERS.equals(path)) {
      return success(this).feedback("securedefaults.chains.success").output(trace.toString()).build();
    }
    var feedback =
        status == 403
            ? "securedefaults.chains.forbidden"
            : status == 404 ? "securedefaults.chains.not-found" : "securedefaults.chains.ok";
    return failed(this).feedback(feedback).output(trace.toString()).build();
  }
}
