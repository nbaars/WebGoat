/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.integration;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

import io.restassured.path.json.JsonPath;
import io.restassured.specification.RequestSpecification;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Solves "The role that wouldn't leave" over REST. */
class RevokedRoleIntegrationTest extends IntegrationTest {

  @Test
  void keepTheRoleThenFixAndTestTheTokenService() {
    startLesson("RevokedRole", true);

    var first = office("REFRESH", "login");
    office("REFRESH", "revoke");
    office("REFRESH", "wait");
    var refreshed =
        session()
            .header("Authorization", "Bearer " + first.getString("access_token"))
            .formParam("lab", "REFRESH")
            .formParam("refresh_token", first.getString("refresh_token"))
            .post(webGoatUrlConfig.url("RevokedRole/office/refresh"))
            .jsonPath();
    approveRefund("refresh", refreshed.getString("access_token"));

    office("LOGIN", "login");
    office("LOGIN", "revoke");
    approveRefund("login", office("LOGIN", "login").getString("access_token"));

    checkAssignment(
        webGoatUrlConfig.url("RevokedRole/fix"),
        Map.of("refresh", "DIRECTORY", "login", "DIRECTORY", "lifetime", "5"),
        true);
    checkAssignment(
        webGoatUrlConfig.url("RevokedRole/contract-test"),
        Map.of("firstLogin", "BEFORE", "routes", "BOTH", "assertion", "BOTH", "control", "OLGA"),
        true);

    checkResults("RevokedRole");
  }

  private RequestSpecification session() {
    return given().relaxedHTTPSValidation().cookie("JSESSIONID", getWebGoatCookie());
  }

  private JsonPath office(String lab, String action) {
    return session()
        .formParam("lab", lab)
        .post(webGoatUrlConfig.url("RevokedRole/office/" + action))
        .jsonPath();
  }

  private void approveRefund(String assignment, String accessToken) {
    session()
        .header("Authorization", "Bearer " + accessToken)
        .post(webGoatUrlConfig.url("RevokedRole/" + assignment + "/refund"))
        .then()
        .statusCode(200)
        .body("lessonCompleted", is(true));
  }
}
