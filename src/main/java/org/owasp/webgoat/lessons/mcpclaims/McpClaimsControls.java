/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.mcpclaims;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.Map;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Match each measured attack to the control that stops it without relying on the model. */
@RestController
@AssignmentHints({"mcpclaims.controls.hint1", "mcpclaims.controls.hint2"})
public class McpClaimsControls implements AssignmentEndpoint {

  static final Map<String, String> ANSWERS =
      Map.of("s1", "pin", "s2", "approve", "s3", "guard", "s4", "fingerprint");
  static final String MODEL = "model";

  @PostMapping("/McpClaims/controls")
  public AttackResult check(@RequestParam Map<String, String> choices) {
    if (ANSWERS.keySet().stream().anyMatch(s -> MODEL.equals(choices.get(s)))) {
      return failed(this).feedback("mcpclaims.controls.model").build();
    }
    long wrong =
        ANSWERS.entrySet().stream()
            .filter(e -> !e.getValue().equals(choices.get(e.getKey())))
            .count();
    if (wrong == 0) {
      return success(this).feedback("mcpclaims.controls.success").build();
    }
    return failed(this).feedback("mcpclaims.controls.wrong").feedbackArgs(wrong).build();
  }
}
