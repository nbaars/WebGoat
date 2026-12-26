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

/** Assignment 2: Tom finishes the learner's connect flow, so his tickets go to the learner. */
@RestController
@RequiredArgsConstructor
@AssignmentHints({
  "accountmixup.assignment2.hint1",
  "accountmixup.assignment2.hint2",
  "accountmixup.assignment2.hint3",
  "accountmixup.assignment2.hint4"
})
public class ForcedLinkAssignment implements AssignmentEndpoint {

  private final MixupState state;

  @PostMapping("/AccountMixup/ticket-code")
  public AttackResult ticketCode(
      @CurrentUsername String username, @RequestParam(defaultValue = "") String ticketCode) {
    var lab = state.forUser(username);
    synchronized (lab) {
      if (lab.ticketCode.equalsIgnoreCase(ticketCode.trim())) {
        return success(this).feedback("accountmixup.assignment2.success").build();
      }
      var toms = lab.goatDesk.link(Person.TOM);
      if (toms.isEmpty()) {
        return failed(this).feedback("accountmixup.assignment2.not-linked").build();
      }
      return failed(this)
          .feedback(
              toms.get().trackerUser() == Person.YOU
                  ? "accountmixup.assignment2.failure"
                  : "accountmixup.assignment2.linked-to-jerry")
          .build();
    }
  }
}
