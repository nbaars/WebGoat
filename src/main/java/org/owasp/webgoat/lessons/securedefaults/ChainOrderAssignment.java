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
import java.util.Locale;
import java.util.Objects;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.securedefaults.ShopChains.Caller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Case 3, the fix: the learner chooses the {@code @Order} of the chains and whether there is a
 * chain for all other requests; five requests then run through the result.
 */
@RestController
@AssignmentHints({
  "securedefaults.order.hint1",
  "securedefaults.order.hint2",
  "securedefaults.order.hint3"
})
public class ChainOrderAssignment implements AssignmentEndpoint {

  static final int MAX_ORDER = 1000;

  record Check(Caller caller, String path, int expected, ShopChains.Decision decision) {
    boolean asExpected() {
      return decision.status() == expected;
    }
  }

  @PostMapping("/SecureDefaults/chains/order")
  public AttackResult order(
      HttpServletRequest servletRequest,
      @RequestParam(value = "publicApiOrder", defaultValue = "") String publicApiOrder,
      @RequestParam(value = "adminApiOrder", defaultValue = "") String adminApiOrder,
      @RequestParam(value = "everythingElse", defaultValue = "false") boolean everythingElse,
      @RequestParam(value = "everythingElseOrder", defaultValue = "")
          String everythingElseOrder) {
    Integer publicOrder;
    Integer adminOrder;
    Integer lastOrder;
    try {
      publicOrder = parse(publicApiOrder);
      adminOrder = parse(adminApiOrder);
      lastOrder = parse(everythingElseOrder);
    } catch (IllegalArgumentException e) {
      return failed(this).feedback("securedefaults.order.invalid").feedbackArgs(MAX_ORDER).build();
    }
    var chains =
        everythingElse
            ? ShopChains.withCatchAll(publicOrder, adminOrder, lastOrder)
            : ShopChains.withOrders(publicOrder, adminOrder);
    if (!chains.startsUp()) {
      return failed(this).feedback("securedefaults.order.startup").build();
    }
    var checks =
        List.of(
            check(chains, servletRequest, Caller.VISITOR, "/api/products", 200),
            check(chains, servletRequest, Caller.CUSTOMER, ShopApi.ADMIN_USERS, 403),
            check(chains, servletRequest, Caller.ADMIN, ShopApi.ADMIN_USERS, 200),
            check(chains, servletRequest, Caller.VISITOR, ShopApi.ACCOUNT_ORDERS, 401),
            check(chains, servletRequest, Caller.CUSTOMER, ShopApi.ACCOUNT_ORDERS, 200));
    var output = table(chains, checks);
    if (checks.stream().allMatch(Check::asExpected)) {
      return success(this).feedback("securedefaults.order.success").output(output).build();
    }
    return failed(this)
        .feedback(problem(checks, Objects.equals(publicOrder, adminOrder)))
        .output(output)
        .build();
  }

  private static String problem(List<Check> checks, boolean sameOrder) {
    boolean adminListIsRight =
        checks.stream()
            .filter(check -> check.path().equals(ShopApi.ADMIN_USERS))
            .allMatch(Check::asExpected);
    if (adminListIsRight) {
      return "securedefaults.order.unmatched";
    }
    return sameOrder ? "securedefaults.order.tie" : "securedefaults.order.still-open";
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
      Caller caller,
      String path,
      int expected) {
    return new Check(caller, path, expected, chains.handle(base, path, caller));
  }

  private static String table(ShopChains chains, List<Check> checks) {
    var html = new StringBuilder("<p>FilterChainProxy tries the chains in this order: ");
    var names = chains.chains().stream().map(c -> c.bean() + " " + c.annotation()).toList();
    html.append(String.join(" &rarr; ", names.stream().map(n -> htmlEscape(n)).toList()));
    html.append("</p><table class=\"table table-sm\"><thead><tr><th>Caller</th><th>Request</th>");
    html.append("<th>Chain</th><th>Expected</th><th>Got</th><th></th></tr></thead><tbody>");
    for (var check : checks) {
      html.append("<tr><td>")
          .append(check.caller().name().toLowerCase(Locale.ROOT))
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
