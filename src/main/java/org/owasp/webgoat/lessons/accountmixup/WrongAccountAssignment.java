/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Assignment 1: find out whose Tracker account GoatDesk linked on the shared laptop. */
@RestController
@RequiredArgsConstructor
@AssignmentHints({
  "accountmixup.assignment1.hint1",
  "accountmixup.assignment1.hint2",
  "accountmixup.assignment1.hint3"
})
public class WrongAccountAssignment implements AssignmentEndpoint {

  private final MixupState state;

  @PostMapping("/AccountMixup/linked-account")
  public AttackResult linkedAccount(
      @CurrentUsername String username, @RequestParam(defaultValue = "") String accountId) {
    var lab = state.forUser(username);
    synchronized (lab) {
      var link = lab.goatDesk.link(Person.YOU);
      if (link.isEmpty()) {
        return failed(this).feedback("accountmixup.assignment1.not-connected").build();
      }
      var answer = accountId.trim();
      if (answer.equals(lab.tracker.account(Person.JERRY).id())) {
        return success(this).feedback("accountmixup.assignment1.success").build();
      }
      if (answer.equals(lab.tracker.account(Person.YOU).id())) {
        return failed(this).feedback("accountmixup.assignment1.own-account").build();
      }
      return failed(this).feedback("accountmixup.assignment1.failure").build();
    }
  }
}
