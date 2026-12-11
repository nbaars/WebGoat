/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import java.util.Map;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.container.assignments.Quiz;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Quiz on where the control belongs when a chatbot writes SQL. */
@RestController
public class AskYourDataQuiz extends Quiz {

  public AskYourDataQuiz() {
    super("askyourdata", 2, 0, 3, 1, 2);
  }

  @PostMapping("/AskYourData/quiz")
  public AttackResult answer(@RequestParam Map<String, String> answers) {
    return check(answers, "askyourdata.quiz.success", "askyourdata.quiz.failure").build();
  }
}
