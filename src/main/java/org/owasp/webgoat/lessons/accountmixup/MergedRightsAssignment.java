/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import static org.springframework.web.util.HtmlUtils.htmlEscape;

import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.Merging;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assignment 3: Tracker adds up the rights of a session and a bearer token without checking that
 * they belong to the same user. The merge is written out in {@link Tracker}, because the real
 * vulnerable filter would pin WebGoat to an old Spring Security.
 */
@RestController
@RequiredArgsConstructor
@AssignmentHints({
  "accountmixup.assignment3.hint1",
  "accountmixup.assignment3.hint2",
  "accountmixup.assignment3.hint3"
})
public class MergedRightsAssignment implements AssignmentEndpoint {

  private final MixupState state;

  @PostMapping("/AccountMixup/tracker/issues/delete")
  public AttackResult delete(
      @CurrentUsername String username,
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
      @RequestParam(defaultValue = "") String issue,
      @RequestParam(defaultValue = "false") boolean sendSession) {
    var lab = state.forUser(username);
    synchronized (lab) {
      var session = sendSession ? Person.YOU : null;
      var token = TrackerApi.bearer(authorization);
      var response = lab.tracker.delete(issue, session, token, Merging.ALWAYS);
      var output = describe(response, lab.tracker);
      if (response.status() == 200 && Tracker.JERRYS_ISSUE.equals(issue)) {
        return success(this).feedback("accountmixup.assignment3.success").output(output).build();
      }
      return failed(this).feedback(feedback(response, session, token)).output(output).build();
    }
  }

  private static String feedback(Tracker.Response response, Person session, String token) {
    if (response.status() == 200) {
      return "accountmixup.assignment3.own-issue";
    }
    if (response.status() == 401) {
      return "accountmixup.assignment3.unauthorized";
    }
    if (session != null && token != null) {
      return "accountmixup.assignment3.both-refused";
    }
    return token == null
        ? "accountmixup.assignment3.session-only"
        : "accountmixup.assignment3.token-only";
  }

  private static String describe(Tracker.Response response, Tracker tracker) {
    var output = "HTTP " + response.status() + ": " + htmlEscape(response.message());
    var caller = response.caller();
    if (caller == null) {
      return output;
    }
    return output
        + "<br/>request ran as: "
        + htmlEscape(tracker.account(caller.person()).name())
        + "<br/>rights: "
        + caller.rights().stream().map(right -> right.scope).collect(Collectors.joining(", "));
  }
}
