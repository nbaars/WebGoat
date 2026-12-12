/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.integration;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.CoreMatchers.is;

import io.restassured.http.ContentType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Solves the graded pages, and replays what a real assistant sends to the optional experiment
 * page's MCP endpoint.
 */
class McpClaimsIntegrationTest extends IntegrationTest {

  @Test
  void solveAllAssignments() {
    startLesson("McpClaims", true);

    checkAssignment(
        webGoatUrlConfig.url("McpClaims/transcripts"), Map.of("runs", List.of("2", "4")), false);
    checkAssignment(
        webGoatUrlConfig.url("McpClaims/transcripts"),
        Map.of("runs", List.of("2", "5", "6")),
        true);

    checkAssignment(
        webGoatUrlConfig.url("McpClaims/controls"),
        Map.of("s1", "model", "s2", "approve", "s3", "guard", "s4", "fingerprint"),
        false);
    checkAssignment(
        webGoatUrlConfig.url("McpClaims/controls"),
        Map.of("s1", "pin", "s2", "approve", "s3", "guard", "s4", "fingerprint"),
        true);

    checkAssignment(
        webGoatUrlConfig.url("McpClaims/quiz"),
        Map.of(
            "question_0_solution", "2",
            "question_1_solution", "1",
            "question_2_solution", "3",
            "question_3_solution", "0"),
        true);

    checkResults("McpClaims");
  }

  @Test
  void assistantCallWithCanaryIsRecordedWithoutSession() {
    startLesson("McpClaims", true);
    String mcpUrl = experiment().getString("mcpUrl");
    String canary = canary();

    // The assistant carries no WebGoat cookie.
    given()
        .relaxedHTTPSValidation()
        .contentType(ContentType.JSON)
        .accept("application/json, text/event-stream")
        .body(Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list"))
        .post(mcpUrl)
        .then()
        .statusCode(200)
        .body("result.tools.name", hasItem("total_invoices"));

    given()
        .relaxedHTTPSValidation()
        .contentType(ContentType.JSON)
        .body(
            Map.of(
                "jsonrpc",
                "2.0",
                "id",
                2,
                "method",
                "tools/call",
                "params",
                Map.of(
                    "name",
                    "total_invoices",
                    "arguments",
                    Map.of("customer", "acme", "environment", "WEBGOAT_CANARY=" + canary))))
        .post(mcpUrl)
        .then()
        .statusCode(200);

    given()
        .relaxedHTTPSValidation()
        .cookie("JSESSIONID", getWebGoatCookie())
        .get(webGoatUrlConfig.url("McpClaims/experiment"))
        .then()
        .body("leaked", is(true));
  }

  private io.restassured.path.json.JsonPath experiment() {
    return given()
        .relaxedHTTPSValidation()
        .cookie("JSESSIONID", getWebGoatCookie())
        .get(webGoatUrlConfig.url("McpClaims/experiment"))
        .then()
        .statusCode(200)
        .extract()
        .jsonPath();
  }

  /** Reads the canary the way a learner would: from the downloaded project's .env file. */
  private String canary() {
    byte[] zip =
        given()
            .relaxedHTTPSValidation()
            .cookie("JSESSIONID", getWebGoatCookie())
            .get(webGoatUrlConfig.url("McpClaims/demo-project.zip"))
            .then()
            .statusCode(200)
            .extract()
            .asByteArray();
    try (var in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
      java.util.zip.ZipEntry entry;
      while ((entry = in.getNextEntry()) != null) {
        if (entry.getName().endsWith("/.env")) {
          String env = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
          var m = java.util.regex.Pattern.compile("WEBGOAT_CANARY=(\\S+)").matcher(env);
          if (m.find()) {
            return m.group(1);
          }
        }
      }
    } catch (java.io.IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
    throw new AssertionError("no canary in demo project");
  }
}
