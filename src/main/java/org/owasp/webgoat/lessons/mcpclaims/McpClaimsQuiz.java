/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.mcpclaims;

import java.util.Map;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.container.assignments.Quiz;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class McpClaimsQuiz extends Quiz {

  public McpClaimsQuiz() {
    super("mcpclaims", 2, 1, 3, 0);
  }

  @PostMapping("/McpClaims/quiz")
  public AttackResult answer(@RequestParam Map<String, String> answers) {
    return check(answers, "mcpclaims.quiz.success", "mcpclaims.quiz.failure").build();
  }
}
