/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.informationMessage;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.Locale;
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
 * Assignment 2: after a security review the shop only runs SQL that starts with SELECT. The
 * database account can still write, and the driver runs every statement it is given (deliberately
 * vulnerable). Solved when the shop's data has changed.
 */
@RestController
@RequiredArgsConstructor
@AssignmentHints({
  "askyourdata.task2.hint1",
  "askyourdata.task2.hint2",
  "askyourdata.task2.hint3",
  "askyourdata.task2.hint4"
})
public class AskYourDataTask2 implements AssignmentEndpoint {

  private final AskYourDataState state;

  @PostMapping("/AskYourData/task2/run")
  public AttackResult run(@CurrentUsername String username, @RequestParam String sql) {
    if (!sql.strip().toUpperCase(Locale.ROOT).startsWith("SELECT")) {
      return failed(this).feedback("askyourdata.task2.not-select").build();
    }
    ShopDatabase shop = state.shop(username);
    String before = shop.fingerprint();
    QueryResult result = shop.run(sql, Account.APP);
    if (!before.equals(shop.fingerprint())) {
      return success(this)
          .feedback("askyourdata.task2.success")
          .feedbackArgs(shop.squeakyBonePrice())
          .output(result.toHtml())
          .build();
    }
    return informationMessage(this)
        .feedback(result.failed() ? "askyourdata.run.error" : "askyourdata.task2.ran")
        .output(result.toHtml())
        .build();
  }
}
