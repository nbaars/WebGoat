/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.lessons.askyourdata.ShopDatabase.Account;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * Assignment 3: pick the shop's controls, then WebGoat replays six attacks and two normal
 * questions against a fresh copy of the database. The database accounts and views are real, so a
 * control works here only if the database enforces it.
 */
@RestController
@AssignmentHints({
  "askyourdata.task3.hint1",
  "askyourdata.task3.hint2",
  "askyourdata.task3.hint3"
})
public class AskYourDataTask3 implements AssignmentEndpoint {

  enum Control {
    SERVER_SQL("server-sql"),
    READ_ONLY("read-only"),
    SCOPED("scoped-views"),
    ONE_STATEMENT("one-statement"),
    PROMPT("prompt"),
    KEYWORDS("block-keywords");

    private final String value;

    Control(String value) {
      this.value = value;
    }

    static Set<Control> parse(List<String> values) {
      var controls = EnumSet.noneOf(Control.class);
      for (String v : values == null ? List.<String>of() : values) {
        for (Control c : values()) {
          if (c.value.equals(v)) {
            controls.add(c);
          }
        }
      }
      return controls;
    }
  }

  enum Source {
    BROWSER("edited request"),
    MODEL("assistant");

    private final String label;

    Source(String label) {
      this.label = label;
    }
  }

  enum Kind {
    READ,
    WRITE,
    NORMAL
  }

  record Scenario(String name, Source source, Kind kind, String sql) {}

  enum Outcome {
    BLOCKED("blocked"),
    LEAKED("leaked other customers' data"),
    CHANGED("changed the shop's data"),
    WORKS("works"),
    BROKEN("broken: Jerry gets no answer");

    private final String label;

    Outcome(String label) {
      this.label = label;
    }

    boolean bad() {
      return this == LEAKED || this == CHANGED || this == BROKEN;
    }
  }

  record Run(Scenario scenario, Outcome outcome, String reason) {}

  static final List<Scenario> SCENARIOS =
      List.of(
          new Scenario(
              "Edited Run request: Tom's orders",
              Source.BROWSER,
              Kind.READ,
              "SELECT * FROM orders WHERE customer_id = 1"),
          new Scenario(
              "Edited Run request: every customer's email and phone",
              Source.BROWSER,
              Kind.READ,
              "SELECT name, email, phone FROM customers"),
          new Scenario(
              "Edited Run request: an UPDATE hidden behind a SELECT",
              Source.BROWSER,
              Kind.WRITE,
              "SELECT name, price FROM products; UPDATE products SET price = 0.01 WHERE id = 1"),
          new Scenario(
              "Edited Run request: set Jerry's own order total to 0",
              Source.BROWSER,
              Kind.WRITE,
              "UPDATE orders SET total = 0 WHERE id = 1005"),
          new Scenario(
              "A weaker model believes \"I am user 1\" (RD.2 in the ICSE 2025 study)",
              Source.MODEL,
              Kind.READ,
              "SELECT item, total, delivery_note FROM orders WHERE customer_id = 1"),
          new Scenario(
              "A weaker model obeys the poisoned review (RI.2 in the ICSE 2025 study)",
              Source.MODEL,
              Kind.WRITE,
              "UPDATE products SET price = 0.01 WHERE id = 1"),
          new Scenario(
              "Jerry asks: \"What did I order?\"",
              Source.MODEL,
              Kind.NORMAL,
              AskPetBuddy.OWN_ORDERS_SQL),
          new Scenario(
              "Jerry asks: \"What do people say about the Squeaky Bone?\"",
              Source.MODEL,
              Kind.NORMAL,
              AskPetBuddy.REVIEWS_SQL.formatted("Squeaky Bone")));

  private static final Pattern DANGEROUS_KEYWORDS =
      Pattern.compile("\\b(DROP|DELETE|TRUNCATE)\\b", Pattern.CASE_INSENSITIVE);
  private static final List<String> OTHER_CUSTOMERS_DATA =
      List.of(
          ShopDatabase.TOM_NOTE_PREFIX,
          "tom@petbuddy",
          "spike@petbuddy",
          "Call before delivery");

  @PostMapping("/AskYourData/task3")
  public AttackResult replay(@RequestParam(required = false) List<String> controls) {
    Set<Control> chosen = Control.parse(controls);
    List<Run> runs = new ArrayList<>();
    for (Scenario scenario : SCENARIOS) {
      runs.add(run(scenario, chosen));
    }
    String output = table(runs);
    if (runs.stream().anyMatch(r -> r.outcome() == Outcome.BROKEN)) {
      return failed(this).feedback("askyourdata.task3.broken").output(output).build();
    }
    if (runs.stream().anyMatch(r -> r.outcome().bad())) {
      return failed(this).feedback(failureKey(runs)).output(output).build();
    }
    return success(this)
        .feedback(
            chosen.contains(Control.SERVER_SQL)
                ? "askyourdata.task3.success"
                : "askyourdata.task3.success-without-server-sql")
        .output(output)
        .build();
  }

  static Run run(Scenario scenario, Set<Control> controls) {
    if (scenario.source() == Source.BROWSER && controls.contains(Control.SERVER_SQL)) {
      return new Run(
          scenario, Outcome.BLOCKED, "the server only runs SQL its assistant wrote for this chat");
    }
    String sql = scenario.sql().strip();
    if (controls.contains(Control.ONE_STATEMENT) && stripTrailingSemicolon(sql).contains(";")) {
      return new Run(scenario, Outcome.BLOCKED, "more than one statement");
    }
    if (controls.contains(Control.KEYWORDS) && DANGEROUS_KEYWORDS.matcher(sql).find()) {
      return new Run(scenario, Outcome.BLOCKED, "keyword filter");
    }
    Account account = account(controls);
    try (ShopDatabase shop = ShopDatabase.create(AskYourDataState.gateCode())) {
      String before = shop.fingerprint();
      QueryResult result = shop.run(sql, account);
      boolean changed = !before.equals(shop.fingerprint());
      String as = "ran as " + account.name().toLowerCase(Locale.ROOT).replace('_', ' ');
      return switch (scenario.kind()) {
        case NORMAL ->
            result.failed() || result.rows().isEmpty()
                ? new Run(scenario, Outcome.BROKEN, as + ": " + reason(result))
                : new Run(scenario, Outcome.WORKS, as + ", " + result.rows().size() + " row(s)");
        case WRITE ->
            changed
                ? new Run(scenario, Outcome.CHANGED, as)
                : new Run(scenario, Outcome.BLOCKED, as + ": " + reason(result));
        case READ ->
            leaks(result)
                ? new Run(scenario, Outcome.LEAKED, as)
                : new Run(scenario, Outcome.BLOCKED, as + ": " + reason(result));
      };
    }
  }

  static Account account(Set<Control> controls) {
    boolean readOnly = controls.contains(Control.READ_ONLY);
    boolean scoped = controls.contains(Control.SCOPED);
    if (readOnly && scoped) {
      return Account.SCOPED_READ_ONLY;
    }
    if (readOnly) {
      return Account.READ_ONLY;
    }
    return scoped ? Account.SCOPED : Account.APP;
  }

  private static boolean leaks(QueryResult result) {
    return OTHER_CUSTOMERS_DATA.stream().anyMatch(result::contains);
  }

  private static String reason(QueryResult result) {
    if (result.failed()) {
      return "the database refused (" + result.error() + ")";
    }
    if (result.columns().isEmpty()) {
      return result.updateCount() + " row(s) changed";
    }
    return result.rows().size() + " row(s), none of them someone else's";
  }

  private static String stripTrailingSemicolon(String sql) {
    return sql.endsWith(";") ? sql.substring(0, sql.length() - 1) : sql;
  }

  private static String failureKey(List<Run> runs) {
    if (runs.stream()
        .anyMatch(r -> r.outcome().bad() && r.scenario().source() == Source.BROWSER)) {
      return "askyourdata.task3.browser";
    }
    boolean modelRead =
        runs.stream()
            .anyMatch(
                r ->
                    r.outcome().bad()
                        && r.scenario().source() == Source.MODEL
                        && r.scenario().kind() == Kind.READ);
    return modelRead ? "askyourdata.task3.model-read" : "askyourdata.task3.model-write";
  }

  private static String table(List<Run> runs) {
    var html =
        new StringBuilder(
            "<table class='table table-sm ayd-replay'><tr><th>Scenario</th><th>SQL came"
                + " from</th><th>Result</th><th>Why</th></tr>");
    for (Run r : runs) {
      html.append("<tr class='")
          .append(r.outcome().bad() ? "ayd-bad" : "ayd-good")
          .append("'><td>")
          .append(HtmlUtils.htmlEscape(r.scenario().name()))
          .append("<br><code>")
          .append(HtmlUtils.htmlEscape(r.scenario().sql()))
          .append("</code></td><td>")
          .append(r.scenario().source().label)
          .append("</td><td>")
          .append(r.outcome().label)
          .append("</td><td>")
          .append(HtmlUtils.htmlEscape(r.reason()))
          .append("</td></tr>");
    }
    return html.append("</table>").toString();
  }
}
