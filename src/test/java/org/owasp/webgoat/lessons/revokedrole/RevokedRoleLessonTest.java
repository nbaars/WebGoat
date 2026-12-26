/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.owasp.webgoat.container.plugins.LessonTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class RevokedRoleLessonTest extends LessonTest {

  private record Tokens(String access, String refresh) {}

  private ResultActions office(String lab, String action) throws Exception {
    return mockMvc.perform(post("/RevokedRole/office/" + action).param("lab", lab));
  }

  private ResultActions refreshRequest(String lab, Tokens tokens) throws Exception {
    return mockMvc.perform(
        post("/RevokedRole/office/refresh")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.access())
            .param("lab", lab)
            .param("refresh_token", tokens.refresh()));
  }

  private Tokens login(String lab) throws Exception {
    return tokens(office(lab, "login"));
  }

  private Tokens refresh(String lab, Tokens tokens) throws Exception {
    return tokens(refreshRequest(lab, tokens).andExpect(status().isOk()));
  }

  private static Tokens tokens(ResultActions result) throws Exception {
    var body = result.andReturn().getResponse().getContentAsString();
    return new Tokens(
        JsonPath.read(body, "$.access_token"), JsonPath.read(body, "$.refresh_token"));
  }

  private ResultActions refund(String assignment, Tokens tokens) throws Exception {
    return mockMvc.perform(
        post("/RevokedRole/" + assignment + "/refund")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.access()));
  }

  private static void solved(ResultActions result, boolean expected) throws Exception {
    result.andExpect(status().isOk()).andExpect(jsonPath("$.lessonCompleted", is(expected)));
  }

  private static void feedback(ResultActions result, String text) throws Exception {
    solved(result, false);
    result.andExpect(jsonPath("$.feedback", containsString(text)));
  }

  @Test
  void refreshOutlivesTheRevocation() throws Exception {
    var tokens = login("REFRESH");
    feedback(refund("refresh", tokens), "Sam still has the role");
    office("REFRESH", "revoke").andExpect(jsonPath("$.roles", contains("clerk")));
    feedback(refund("refresh", tokens), "from before the revocation");

    var early = refresh("REFRESH", tokens);
    feedback(refund("refresh", early), "waiting does not help");

    office("REFRESH", "wait");
    refund("refresh", early).andExpect(jsonPath("$.output", containsString("401")));
    solved(refund("refresh", refresh("REFRESH", early)), true);
  }

  @Test
  void loginInTheFirstAssignmentReadsTheDirectory() throws Exception {
    login("REFRESH");
    office("REFRESH", "revoke");
    refund("refresh", login("REFRESH")).andExpect(jsonPath("$.output", containsString("403")));
  }

  @Test
  void loginDuringAnOpenSessionBringsTheRoleBack() throws Exception {
    var tokens = login("LOGIN");
    office("LOGIN", "revoke");
    feedback(refund("login", tokens), "from before the revocation");
    solved(refund("login", login("LOGIN")), true);
  }

  @Test
  void refreshLogoutOrWaitingClosesTheLoginRoute() throws Exception {
    var tokens = login("LOGIN");
    office("LOGIN", "revoke");
    feedback(refund("login", refresh("LOGIN", tokens)), "does not have the role");
    feedback(refund("login", login("LOGIN")), "does not have the role");

    for (var action : new String[] {"logout", "wait"}) {
      office("LOGIN", "reset");
      login("LOGIN");
      office("LOGIN", "revoke");
      office("LOGIN", action);
      feedback(refund("login", login("LOGIN")), "does not have the role");
    }
  }

  @Test
  void tokensOfOneAssignmentDoNotWorkInTheOther() throws Exception {
    refund("login", login("REFRESH")).andExpect(jsonPath("$.output", containsString("401")));
  }

  @Test
  void missingOrBrokenTokensGiveA401() throws Exception {
    refund("refresh", new Tokens("not.a.token", ""))
        .andExpect(jsonPath("$.output", containsString("401")));
    mockMvc
        .perform(post("/RevokedRole/login/refund"))
        .andExpect(jsonPath("$.output", containsString("401")));
    refreshRequest("REFRESH", new Tokens("", "")).andExpect(status().isUnauthorized());
  }

  @Test
  void resetGivesSamTheRoleBack() throws Exception {
    office("REFRESH", "revoke");
    office("REFRESH", "reset");
    mockMvc
        .perform(get("/RevokedRole/office").param("lab", "REFRESH"))
        .andExpect(jsonPath("$.roles", contains("clerk", "refund-approver")))
        .andExpect(jsonPath("$.revoked", is(false)));
  }

  private ResultActions fix(String refresh, String login, String lifetime) throws Exception {
    return mockMvc.perform(
        post("/RevokedRole/fix")
            .param("refresh", refresh)
            .param("login", login)
            .param("lifetime", lifetime));
  }

  @Test
  void readingTheDirectoryWithAShortLifetimeIsTheFix() throws Exception {
    solved(fix("DIRECTORY", "DIRECTORY", "120"), false);
    solved(fix("DIRECTORY", "DIRECTORY", "5"), true);
  }

  @Test
  void incompleteFormsAskForEveryChoice() throws Exception {
    feedback(fix("", "DIRECTORY", "5"), "every setting");
    feedback(fix("DIRECTORY", "DIRECTORY", ""), "every setting");
    feedback(mockMvc.perform(post("/RevokedRole/contract-test")), "every setting");
  }

  private ResultActions contractTest(String assertion) throws Exception {
    return mockMvc.perform(
        post("/RevokedRole/contract-test")
            .param("firstLogin", "BEFORE")
            .param("routes", "BOTH")
            .param("assertion", assertion)
            .param("control", "OLGA"));
  }

  @Test
  void contractTestExplainsOnlyTheBuildsItMisses() throws Exception {
    solved(
        contractTest("TOKEN")
            .andExpect(jsonPath("$.output", containsString("Broken build C: ")))
            .andExpect(jsonPath("$.output", not(containsString("Broken build D: ")))),
        false);
    solved(contractTest("BOTH"), true);
  }
}
