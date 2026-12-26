/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.revokedrole.TokenService.RejectedException;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.LoginRoles;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.RefreshRoles;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assignment 4: the learner assembles a contract test from four choices. WebGoat runs it against one
 * correct token service and five broken ones. No code from the learner is executed.
 */
@RestController
@AssignmentHints({
  "revokedrole.assignment4.hint1",
  "revokedrole.assignment4.hint2",
  "revokedrole.assignment4.hint3",
  "revokedrole.assignment4.hint4"
})
public class ContractTestAssignment implements AssignmentEndpoint {

  enum FirstLogin {
    BEFORE,
    AFTER
  }

  enum Routes {
    LOGIN(Route.LOGIN),
    REFRESH(Route.REFRESH),
    BOTH(Route.LOGIN, Route.REFRESH);

    private final List<Route> routes;

    Routes(Route... routes) {
      this.routes = List.of(routes);
    }
  }

  enum Assertion {
    TOKEN,
    REFUND,
    BOTH
  }

  enum Control {
    OLGA,
    NONE
  }

  record ContractTest(FirstLogin firstLogin, Routes routes, Assertion assertion, Control control) {}

  /** The builds the test runs against. The descriptions are shown when a test misses the build. */
  enum Build {
    SAFE("The correct build", TokenServiceConfig.safe()),
    A(
        "Refresh copies the roles from the old token",
        TokenServiceConfig.of(RefreshRoles.COPY_TOKEN, LoginRoles.DIRECTORY)),
    B(
        "Login continues the open session with its old roles",
        TokenServiceConfig.of(RefreshRoles.DIRECTORY, LoginRoles.REUSE_SESSION)),
    C(
        "The token has no roles in it, the server keeps the old ones in the session",
        TokenServiceConfig.of(RefreshRoles.SESSION_RECORD, LoginRoles.REUSE_SESSION)
            .withRolesOnlyInSession()),
    D(
        "The refund API checks the directory, but the token still carries the old role",
        TokenServiceConfig.of(RefreshRoles.COPY_TOKEN, LoginRoles.REUSE_SESSION)
            .withLiveRefundCheck()),
    E("Nobody gets any role any more", TokenServiceConfig.safe().withoutAnyRoles());

    private final String description;
    private final TokenServiceConfig config;

    Build(String description, TokenServiceConfig config) {
      this.description = description;
      this.config = config;
    }
  }

  @PostMapping("/RevokedRole/contract-test")
  public AttackResult run(
      @RequestParam(required = false) FirstLogin firstLogin,
      @RequestParam(required = false) Routes routes,
      @RequestParam(required = false) Assertion assertion,
      @RequestParam(required = false) Control control) {
    if (firstLogin == null || routes == null || assertion == null || control == null) {
      return failed(this).feedback("revokedrole.form.incomplete").build();
    }
    var results = runAgainstAllBuilds(new ContractTest(firstLogin, routes, assertion, control));
    var output = table(results);
    if (asExpected(results)) {
      return success(this).feedback("revokedrole.assignment4.success").output(output).build();
    }
    return failed(this).feedback("revokedrole.assignment4.failed").output(output).build();
  }

  static Map<Build, Boolean> runAgainstAllBuilds(ContractTest test) {
    var results = new EnumMap<Build, Boolean>(Build.class);
    for (var build : Build.values()) {
      results.put(build, isGreen(test, build.config));
    }
    return results;
  }

  /** Green on the correct build and red on every broken one. */
  static boolean asExpected(Map<Build, Boolean> results) {
    return results.entrySet().stream().allMatch(e -> e.getValue() == (e.getKey() == Build.SAFE));
  }

  static boolean isGreen(ContractTest test, TokenServiceConfig config) {
    return test.routes().routes.stream().allMatch(route -> isGreen(test, config, route));
  }

  private static boolean isGreen(ContractTest test, TokenServiceConfig config, Route route) {
    var service = new TokenService(config);
    try {
      var before =
          test.firstLogin() == FirstLogin.BEFORE ? service.login(UserDirectory.SAM) : null;
      service.revokeRole(UserDirectory.SAM, UserDirectory.REFUND_APPROVER);
      if (before == null) {
        before = service.login(UserDirectory.SAM);
      }
      var after = route.newToken(service, UserDirectory.SAM, before).accessToken();

      if (test.assertion() != Assertion.REFUND
          && service.read(after).roles().contains(UserDirectory.REFUND_APPROVER)) {
        return false;
      }
      if (test.assertion() != Assertion.TOKEN && service.approveRefund(after) != null) {
        return false;
      }
      return test.control() == Control.NONE
          || service.approveRefund(route.newToken(service, UserDirectory.OLGA)) != null;
    } catch (RejectedException e) {
      return false;
    }
  }

  private static String table(Map<Build, Boolean> results) {
    var html = new StringBuilder("<table class=\"table table-sm\"><thead><tr><th>Build</th>");
    html.append("<th>Your test should be</th><th>Your test is</th><th></th></tr></thead><tbody>");
    results.forEach(
        (build, green) -> {
          boolean safe = build == Build.SAFE;
          boolean ok = green == safe;
          // Only a missed bug is explained, so the table does not give away the other builds.
          var name =
              safe
                  ? build.description
                  : "Broken build " + build + (ok ? "" : ": " + build.description);
          html.append("<tr><td>")
              .append(name)
              .append("</td><td>")
              .append(safe ? "green" : "red")
              .append("</td><td>")
              .append(green ? "green" : "red")
              .append("</td><td>")
              .append(ok ? "&#10004;" : "&#10008;")
              .append("</td></tr>");
        });
    return html.append("</tbody></table>").toString();
  }
}
