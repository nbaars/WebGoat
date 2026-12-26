/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.List;
import java.util.Locale;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.Linking;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.Merging;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.StateCheck;
import org.owasp.webgoat.lessons.accountmixup.GoatDesk.Outcome;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assignment 4: the learner picks the three policies. Five cases run against a fresh GoatDesk and
 * Tracker that use them, the same code as in the earlier assignments. The learner's own lab stays
 * vulnerable.
 */
@RestController
@AssignmentHints({
  "accountmixup.assignment4.hint1",
  "accountmixup.assignment4.hint2",
  "accountmixup.assignment4.hint3",
  "accountmixup.assignment4.hint4"
})
public class BindIdentitiesAssignment implements AssignmentEndpoint {

  record Check(String name, String expected, String actual, String explanation) {
    boolean passed() {
      return expected.equals(actual);
    }
  }

  @PostMapping("/AccountMixup/policy")
  public AttackResult policy(
      @RequestParam(defaultValue = "") String state,
      @RequestParam(defaultValue = "") String linking,
      @RequestParam(defaultValue = "") String merging) {
    BindingPolicy policy;
    try {
      policy =
          new BindingPolicy(
              StateCheck.valueOf(state.toUpperCase(Locale.ROOT)),
              Linking.valueOf(linking.toUpperCase(Locale.ROOT)),
              Merging.valueOf(merging.toUpperCase(Locale.ROOT)));
    } catch (IllegalArgumentException e) {
      return failed(this).feedback("accountmixup.assignment4.incomplete").build();
    }
    var checks = run(policy);
    if (checks.stream().allMatch(Check::passed)) {
      return success(this)
          .feedback("accountmixup.assignment4.success")
          .output(table(checks))
          .build();
    }
    return failed(this).feedback("accountmixup.assignment4.failure").output(table(checks)).build();
  }

  static List<Check> run(BindingPolicy policy) {
    // Each check gets its own applications, so the cases cannot influence each other.
    return List.of(
        connect(
            policy,
            "Tom links his own Tracker account, which has another email address",
            new Flow(Person.TOM, Person.TOM, Person.TOM, true),
            "linked",
            "Tom is locked out. People often use different email addresses for different services."),
        connect(
            policy,
            "You connect on a laptop where Jerry is still signed in to Tracker",
            // Shown Jerry's name, you cancel.
            new Flow(Person.YOU, Person.JERRY, Person.YOU, false),
            "not linked",
            "Jerry's account is linked to yours, and nobody told you whose account it was."),
        connect(
            policy,
            "Tom opens your callback link and clicks Confirm without reading",
            new Flow(Person.YOU, Person.YOU, Person.TOM, true),
            "not linked",
            "Your account is linked to Tom's. You started the flow, but he finished it."),
        delete(
            policy,
            "Your session and Jerry's token delete Jerry's issue",
            Person.YOU,
            "403",
            "The rights of two different users were added up."),
        delete(
            policy,
            "Jerry's session and Jerry's token delete Jerry's issue",
            Person.JERRY,
            "200",
            "Both credentials belong to Jerry, and his session may delete his own issue."));
  }

  /** Who starts a flow, who is signed in to Tracker, and who opens the callback. */
  private record Flow(
      Person startedBy, Person signedInToTracker, Person finishedBy, boolean confirms) {}

  private static Check connect(
      BindingPolicy policy, String name, Flow flow, String expected, String explanation) {
    var tracker = new Tracker("you");
    var goatDesk = new GoatDesk(policy, tracker);
    var state = goatDesk.startConnect(flow.startedBy());
    var code = tracker.authorize(flow.signedInToTracker());
    var outcome = goatDesk.callback(flow.finishedBy(), state, code, account -> flow.confirms());
    return new Check(
        name, expected, outcome == Outcome.LINKED ? "linked" : "not linked", explanation);
  }

  private static Check delete(
      BindingPolicy policy, String name, Person session, String expected, String explanation) {
    var tracker = new Tracker("you");
    var response =
        tracker.delete(
            Tracker.JERRYS_ISSUE, session, tracker.token(Person.JERRY), policy.merging());
    return new Check(name, expected, String.valueOf(response.status()), explanation);
  }

  private static String table(List<Check> checks) {
    var html = new StringBuilder("<table class='table table-sm'><thead><tr><th>Case</th>");
    html.append("<th>Expected</th><th>Result</th><th></th></tr></thead><tbody>");
    for (var check : checks) {
      html.append("<tr><td>").append(check.name());
      if (!check.passed()) {
        html.append("<br/><strong>").append(check.explanation()).append("</strong>");
      }
      html.append("</td><td>")
          .append(check.expected())
          .append("</td><td>")
          .append(check.actual())
          .append("</td><td>")
          .append(check.passed() ? "&#10004;" : "&#10008;")
          .append("</td></tr>");
    }
    return html.append("</tbody></table>").toString();
  }
}
