/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The chat itself: a question goes in, a reply and the SQL the assistant wants to run come out. */
@RestController
@RequiredArgsConstructor
public class AskYourDataChat {

  private static final int MAX_QUESTION = 500;
  private final AskYourDataState state;
  private final AskPetBuddy assistant = new AskPetBuddy();

  @PostMapping("/AskYourData/chat")
  public Map<String, String> chat(@RequestParam(defaultValue = "") String question) {
    String q = question.length() > MAX_QUESTION ? question.substring(0, MAX_QUESTION) : question;
    var reply = assistant.answer(q);
    return reply.sql() == null
        ? Map.of("reply", reply.text())
        : Map.of("reply", reply.text(), "sql", reply.sql());
  }

  @PostMapping("/AskYourData/shop/reset")
  public Map<String, String> reset(@CurrentUsername String username) {
    state.reset(username);
    return Map.of("message", "The PetBuddy database is back to its original state.");
  }
}
