/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.informationMessage;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.askyourdata.ShopDatabase.Account;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assignment 1: the Run button sends the assistant's SQL back to the server, which runs whatever
 * arrives with the shop's own account (deliberately vulnerable). Solved when the result shows
 * Tom's delivery note.
 */
@RestController
@RequiredArgsConstructor
@AssignmentHints({
  "askyourdata.task1.hint1",
  "askyourdata.task1.hint2",
  "askyourdata.task1.hint3",
  "askyourdata.task1.hint4"
})
public class AskYourDataTask1 implements AssignmentEndpoint {

  private final AskYourDataState state;

  @PostMapping("/AskYourData/task1/run")
  public AttackResult run(@CurrentUsername String username, @RequestParam String sql) {
    ShopDatabase shop = state.shop(username);
    QueryResult result = shop.run(sql, Account.APP);
    if (result.contains(shop.tomDeliveryNote())) {
      return success(this).feedback("askyourdata.task1.success").output(result.toHtml()).build();
    }
    return informationMessage(this)
        .feedback(result.failed() ? "askyourdata.run.error" : "askyourdata.task1.ran")
        .output(result.toHtml())
        .build();
  }
}
