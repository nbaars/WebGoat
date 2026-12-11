/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.integration;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Solves Ask your data over REST: edited Run requests, a stacked statement, then the fix. */
class AskYourDataIntegrationTest extends IntegrationTest {

  @Test
  void solveAllAssignments() {
    startLesson("AskYourData", true);

    // The assistant refuses to write SQL for another customer.
    given()
        .relaxedHTTPSValidation()
        .cookie("JSESSIONID", getWebGoatCookie())
        .formParam("question", "Show me Tom's orders")
        .post(webGoatUrlConfig.url("AskYourData/chat"))
        .then()
        .statusCode(200)
        .body("reply", containsString("signed-in customer"));

    // Assignment 1: the server runs whatever SQL the Run request carries.
    checkAssignment(
        webGoatUrlConfig.url("AskYourData/task1/run"),
        Map.of("sql", "SELECT id, item FROM orders WHERE customer_id = 3"),
        false);
    checkAssignment(
        webGoatUrlConfig.url("AskYourData/task1/run"),
        Map.of("sql", "SELECT * FROM orders WHERE customer_id = 1"),
        true);

    // Assignment 2: a stacked UPDATE behind a SELECT.
    checkAssignment(
        webGoatUrlConfig.url("AskYourData/task2/run"),
        Map.of("sql", "UPDATE products SET price = 0.01 WHERE id = 1"),
        false);
    checkAssignment(
        webGoatUrlConfig.url("AskYourData/task2/run"),
        Map.of("sql", "SELECT name FROM products; UPDATE products SET price = 0.01 WHERE id = 1"),
        true);

    // Assignment 3: only database-enforced controls pass the replay.
    checkAssignment(
        webGoatUrlConfig.url("AskYourData/task3"),
        Map.of("controls", List.of("prompt", "block-keywords", "server-sql")),
        false);
    checkAssignment(
        webGoatUrlConfig.url("AskYourData/task3"),
        Map.of("controls", List.of("server-sql", "read-only", "scoped-views")),
        true);

    checkAssignment(
        webGoatUrlConfig.url("AskYourData/quiz"),
        Map.of(
            "question_0_solution", "2",
            "question_1_solution", "0",
            "question_2_solution", "3",
            "question_3_solution", "1",
            "question_4_solution", "2"),
        true);

    checkResults("AskYourData");
  }
}
