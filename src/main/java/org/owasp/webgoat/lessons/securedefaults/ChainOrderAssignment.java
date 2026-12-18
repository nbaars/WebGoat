/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;
import static org.springframework.web.util.HtmlUtils.htmlEscape;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Case 3, the fix: the learner chooses the {@code @Order} of both chains, and three requests run
 * through them.
 */
@RestController
@AssignmentHints({"securedefaults.order.hint1", "securedefaults.order.hint2"})
public class ChainOrderAssignment implements AssignmentEndpoint {

  static final int MAX_ORDER = 1000;

  record Check(String who, String path, boolean admin, int expected, ShopChains.Decision decision) {
    boolean asExpected() {
      return decision.status() == expected;
    }
  }

  @PostMapping("/SecureDefaults/chains/order")
  public AttackResult order(
      HttpServletRequest servletRequest,
      @RequestParam(value = "publicApiOrder", defaultValue = "") String publicApiOrder,
      @RequestParam(value = "adminApiOrder", defaultValue = "") String adminApiOrder) {
    Integer publicOrder;
    Integer adminOrder;
    try {
      publicOrder = parse(publicApiOrder);
      adminOrder = parse(adminApiOrder);
    } catch (IllegalArgumentException e) {
      return failed(this).feedback("securedefaults.order.invalid").feedbackArgs(MAX_ORDER).build();
    }
    var chains = ShopChains.withOrders(publicOrder, adminOrder);
    var checks =
        List.of(
            check(chains, servletRequest, "customer", "/api/products", false, 200),
            check(chains, servletRequest, "customer", ShopApi.ADMIN_USERS, false, 403),
            check(chains, servletRequest, "admin", ShopApi.ADMIN_USERS, true, 200));
    var output = table(chains, checks);
    if (checks.stream().allMatch(Check::asExpected)) {
      return success(this).feedback("securedefaults.order.success").output(output).build();
    }
    var feedback =
        Objects.equals(publicOrder, adminOrder)
            ? "securedefaults.order.tie"
            : "securedefaults.order.still-open";
    return failed(this).feedback(feedback).output(output).build();
  }

  static Integer parse(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    int order = Integer.parseInt(value.trim());
    if (Math.abs(order) > MAX_ORDER) {
      throw new IllegalArgumentException("out of range");
    }
    return order;
  }

  private static Check check(
      ShopChains chains,
      HttpServletRequest base,
      String who,
      String path,
      boolean admin,
      int expected) {
    return new Check(who, path, admin, expected, chains.handle(base, path, admin));
  }

  private static String table(ShopChains chains, List<Check> checks) {
    var html = new StringBuilder("<p>FilterChainProxy tries the chains in this order: ");
    var names = chains.chains().stream().map(c -> c.bean() + " " + c.annotation()).toList();
    html.append(String.join(" &rarr; ", names.stream().map(n -> htmlEscape(n)).toList()));
    html.append("</p><table class=\"table table-sm\"><thead><tr><th>Caller</th><th>Request</th>");
    html.append("<th>Chain</th><th>Expected</th><th>Got</th><th></th></tr></thead><tbody>");
    for (var check : checks) {
      html.append("<tr><td>")
          .append(check.who())
          .append("</td><td><code>GET ")
          .append(check.path())
          .append("</code></td><td>")
          .append(check.decision().chain().map(ShopChains.Chain::bean).orElse("none"))
          .append("</td><td>")
          .append(check.expected())
          .append("</td><td>")
          .append(check.decision().status())
          .append("</td><td>")
          .append(check.asExpected() ? "&#10004;" : "&#10008;")
          .append("</td></tr>");
    }
    return html.append("</tbody></table>").toString();
  }
}
