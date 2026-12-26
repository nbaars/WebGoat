/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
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
 * Assignment 3: the learner picks the settings of the token service. WebGoat builds that service and
 * runs Sam, Tina and Olga through it. Only one combination passes all checks.
 */
@RestController
@AssignmentHints({
  "revokedrole.assignment3.hint1",
  "revokedrole.assignment3.hint2",
  "revokedrole.assignment3.hint3"
})
public class TokenServiceFixAssignment implements AssignmentEndpoint {

  static final int LONG_LIFETIME = 120;

  record Check(String name, String expected, String actual, boolean ok) {}

  @PostMapping("/RevokedRole/fix")
  public AttackResult fix(
      @RequestParam(required = false) RefreshRoles refresh,
      @RequestParam(required = false) LoginRoles login,
      @RequestParam(defaultValue = "0") int lifetime) {
    if (refresh == null
        || login == null
        || (lifetime != TokenServiceConfig.SHORT_LIFETIME && lifetime != LONG_LIFETIME)) {
      return failed(this).feedback("revokedrole.form.incomplete").build();
    }
    var checks = run(TokenServiceConfig.of(refresh, login).withLifetimeMinutes(lifetime));
    var output = table(checks);
    if (checks.stream().allMatch(Check::ok)) {
      return success(this).feedback("revokedrole.assignment3.success").output(output).build();
    }
    return failed(this).feedback("revokedrole.assignment3.failed").output(output).build();
  }

  static List<Check> run(TokenServiceConfig config) {
    Consumer<TokenService> revokeSam =
        service -> service.revokeRole(UserDirectory.SAM, UserDirectory.REFUND_APPROVER);
    Consumer<TokenService> moveTina = service -> service.leaveTeam(UserDirectory.TINA);
    var checks = new ArrayList<Check>();
    for (var route : Route.values()) {
      checks.add(
          newToken(
              config, "An admin revokes Sam's role, then Sam ", UserDirectory.SAM, route, revokeSam));
      checks.add(
          newToken(config, "Tina leaves her team, then she ", UserDirectory.TINA, route, moveTina));
    }

    var service = new TokenService(config);
    var old = service.login(UserDirectory.SAM);
    revokeSam.accept(service);
    service.advance(Duration.ofMinutes(TokenServiceConfig.SHORT_LIFETIME));
    boolean accepted = approves(service, old.accessToken());
    checks.add(
        new Check(
            "Sam uses the old token five minutes after the revocation",
            "refused",
            accepted ? "refund approved" : "refused",
            !accepted));

    service = new TokenService(config);
    boolean olgaWorks = true;
    for (var route : Route.values()) {
      olgaWorks &= approves(service, route.newToken(service, UserDirectory.OLGA));
    }
    checks.add(
        new Check(
            "Olga, who keeps the role, approves a refund",
            "refund approved",
            olgaWorks ? "refund approved" : "refused",
            olgaWorks));
    return checks;
  }

  private static Check newToken(
      TokenServiceConfig config,
      String event,
      String user,
      Route route,
      Consumer<TokenService> change) {
    var service = new TokenService(config);
    var before = service.login(user);
    change.accept(service);
    boolean stale;
    try {
      stale = approves(service, route.newToken(service, user, before).accessToken());
    } catch (RejectedException e) {
      stale = false;
    }
    return new Check(
        event + (route == Route.LOGIN ? "logs in again" : "refreshes"),
        "no refund",
        stale ? "refund approved" : "no refund",
        !stale);
  }

  private static boolean approves(TokenService service, String accessToken) {
    try {
      return service.approveRefund(accessToken) != null;
    } catch (RejectedException e) {
      return false;
    }
  }

  private static String table(List<Check> checks) {
    var html = new StringBuilder("<table class=\"table table-sm\"><thead><tr><th>Check</th>");
    html.append("<th>Expected</th><th>Your service</th><th></th></tr></thead><tbody>");
    for (var check : checks) {
      html.append("<tr><td>")
          .append(check.name())
          .append("</td><td>")
          .append(check.expected())
          .append("</td><td>")
          .append(check.actual())
          .append("</td><td>")
          .append(check.ok() ? "&#10004;" : "&#10008;")
          .append("</td></tr>");
    }
    return html.append("</tbody></table>").toString();
  }
}
