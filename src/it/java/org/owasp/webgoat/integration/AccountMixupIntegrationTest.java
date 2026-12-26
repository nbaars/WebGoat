/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.integration;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

import io.restassured.specification.RequestSpecification;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Solves the account mix-up lesson over REST. */
class AccountMixupIntegrationTest extends IntegrationTest {

  @Test
  void linkTheWrongAccountsThenBindThem() {
    startLesson("AccountMixup", true);

    String jerrysToken =
        session().get(callbackLink("SHARED_LAPTOP")).jsonPath().getString("access_token");
    String accountId =
        session()
            .header("Authorization", "Bearer " + jerrysToken)
            .get(webGoatUrlConfig.url("AccountMixup/tracker/me"))
            .jsonPath()
            .getString("account_id");
    checkAssignment(
        webGoatUrlConfig.url("AccountMixup/linked-account"), Map.of("accountId", accountId), true);

    session()
        .formParam("link", callbackLink("OWN_LAPTOP"))
        .post(webGoatUrlConfig.url("AccountMixup/tom/open"))
        .then()
        .statusCode(200)
        .body("connected", is(true));
    String ticket =
        session()
            .get(webGoatUrlConfig.url("AccountMixup/tracker/issues"))
            .jsonPath()
            .getString("[1].description");
    checkAssignment(
        webGoatUrlConfig.url("AccountMixup/ticket-code"),
        Map.of("ticketCode", ticket.substring(ticket.indexOf("PAY-"))),
        true);

    session()
        .header("Authorization", "Bearer " + jerrysToken)
        .formParams(Map.of("issue", "TRK-207", "sendSession", "true"))
        .post(webGoatUrlConfig.url("AccountMixup/tracker/issues/delete"))
        .then()
        .statusCode(200)
        .body("lessonCompleted", is(true));

    checkAssignment(
        webGoatUrlConfig.url("AccountMixup/policy"),
        Map.of("state", "same_session", "linking", "confirm", "merging", "same_user"),
        true);
    checkAssignment(
        webGoatUrlConfig.url("AccountMixup/quiz"),
        Map.of(
            "question_0_solution", "1",
            "question_1_solution", "3",
            "question_2_solution", "0",
            "question_3_solution", "2",
            "question_4_solution", "1"),
        true);

    checkResults("AccountMixup");
  }

  private RequestSpecification session() {
    return given().relaxedHTTPSValidation().cookie("JSESSIONID", getWebGoatCookie());
  }

  /** Goes through the connect flow up to the absolute link back to GoatDesk. */
  private String callbackLink(String browser) {
    String state =
        session()
            .post(webGoatUrlConfig.url("AccountMixup/goatdesk/connect"))
            .jsonPath()
            .getString("state");
    String callback =
        session()
            .formParams(Map.of("browser", browser, "state", state))
            .post(webGoatUrlConfig.url("AccountMixup/tracker/authorize"))
            .jsonPath()
            .getString("callback");
    return webGoatUrlConfig.url("AccountMixup/goatdesk/callback")
        + callback.substring(callback.indexOf('?'));
  }
}
