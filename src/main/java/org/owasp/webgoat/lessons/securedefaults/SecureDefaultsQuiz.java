/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import java.util.Map;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.container.assignments.Quiz;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Which of these definitions keeps the secure default? Questions in js/questions_securedefaults.json. */
@RestController
public class SecureDefaultsQuiz extends Quiz {

  public SecureDefaultsQuiz() {
    super("securedefaults", 2, 0, 3, 1, 2);
  }

  @PostMapping("/SecureDefaults/quiz")
  public AttackResult answer(@RequestParam Map<String, String> answers) {
    return check(answers, "securedefaults.quiz.success", "securedefaults.quiz.failure").build();
  }
}
