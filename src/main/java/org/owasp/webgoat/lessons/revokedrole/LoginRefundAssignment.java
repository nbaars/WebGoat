/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;
import static org.springframework.web.util.HtmlUtils.htmlEscape;

import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.revokedrole.BackOffice.Lab;
import org.owasp.webgoat.lessons.revokedrole.TokenService.AccessToken;
import org.owasp.webgoat.lessons.revokedrole.TokenService.RejectedException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assignment 2: refresh now reads the directory, but a login while a session is still open gets the
 * roles that session started with.
 */
@RestController
@RequiredArgsConstructor
@AssignmentHints({
  "revokedrole.assignment2.hint1",
  "revokedrole.assignment2.hint2",
  "revokedrole.assignment2.hint3"
})
public class LoginRefundAssignment implements AssignmentEndpoint {

  private final BackOffice backOffice;

  @PostMapping("/RevokedRole/login/refund")
  public AttackResult approveRefund(
      @CurrentUsername String username,
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
    var office = backOffice.forLearner(username, Lab.LOGIN);
    AccessToken token;
    try {
      token = office.approveRefund(BackOfficeApi.bearer(authorization));
    } catch (RejectedException e) {
      return failed(this)
          .feedback("revokedrole.refund.unauthorized")
          .output("HTTP 401 Unauthorized: " + htmlEscape(e.getMessage()))
          .build();
    }
    if (token == null) {
      return failed(this)
          .feedback("revokedrole.assignment2.forbidden")
          .output("HTTP 403 Forbidden: refund-approver is required")
          .build();
    }
    var output = "HTTP 200 OK: refund approved by " + htmlEscape(token.user());
    if (office.revokedAt() == null) {
      return failed(this).feedback("revokedrole.refund.not-revoked").output(output).build();
    }
    if (!token.issuedAt().isAfter(office.revokedAt())) {
      return failed(this).feedback("revokedrole.assignment2.old-token").output(output).build();
    }
    return success(this).feedback("revokedrole.assignment2.success").output(output).build();
  }
}
