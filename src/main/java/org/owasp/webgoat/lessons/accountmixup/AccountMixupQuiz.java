/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import java.util.Map;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.container.assignments.Quiz;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Quiz for the account mix-up lesson. */
@RestController
public class AccountMixupQuiz extends Quiz {

  public AccountMixupQuiz() {
    super("accountmixup", 1, 3, 0, 2, 1);
  }

  @PostMapping("/AccountMixup/quiz")
  public AttackResult answer(@RequestParam Map<String, String> answers) {
    return check(answers, "accountmixup.quiz.success", "accountmixup.quiz.failure").build();
  }
}
