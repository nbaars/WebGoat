/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.util.ArrayList;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.owasp.webgoat.container.plugins.LessonTest;
import org.owasp.webgoat.container.users.WebGoatUser;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.Linking;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.Merging;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.StateCheck;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AccountMixupLessonTest extends LessonTest {

  private static final String SHARED = "SHARED_LAPTOP";
  private static final String OWN = "OWN_LAPTOP";

  @Autowired private MixupState state;

  @BeforeEach
  void freshLab() {
    state.initialize(new WebGoatUser("test", "password"));
  }

  private <T> T read(MockHttpServletRequestBuilder request, String path) throws Exception {
    return JsonPath.read(
        mockMvc.perform(request).andReturn().getResponse().getContentAsString(), path);
  }

  /** Goes through the connect flow up to the link back to GoatDesk, without opening it. */
  private String callbackLink(String browser) throws Exception {
    String flow = read(post("/AccountMixup/goatdesk/connect"), "$.state");
    return read(
        post("/AccountMixup/tracker/authorize").param("browser", browser).param("state", flow),
        "$.callback");
  }

  private String connect(String browser) throws Exception {
    return read(get(URI.create(callbackLink(browser))), "$.access_token");
  }

  private ResultActions tomOpens(String link) throws Exception {
    return mockMvc.perform(post("/AccountMixup/tom/open").param("link", link));
  }

  private ResultActions delete(String issue, boolean session, String token) throws Exception {
    var request =
        post("/AccountMixup/tracker/issues/delete")
            .param("issue", issue)
            .param("sendSession", String.valueOf(session));
    if (token != null) {
      request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
    return mockMvc.perform(request);
  }

  private ResultActions submit(String path, String name, String value) throws Exception {
    return mockMvc.perform(post(path).param(name, value));
  }

  @Test
  void sharedLaptopLinksJerrysAccount() throws Exception {
    mockMvc
        .perform(get("/AccountMixup/tracker/consent").param("browser", SHARED))
        .andExpect(jsonPath("$.initial", is("J")));
    var token = connect(SHARED);
    var me = get("/AccountMixup/tracker/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    mockMvc.perform(me).andExpect(jsonPath("$.name", is("Jerry")));

    submit("/AccountMixup/linked-account", "accountId", read(me, "$.account_id"))
        .andExpect(jsonPath("$.lessonCompleted", is(true)));
  }

  @Test
  void accountIdNeedsAConnectionAndTheRightAccount() throws Exception {
    var tracker = state.forUser("test").tracker;
    submit("/AccountMixup/linked-account", "accountId", tracker.account(Person.JERRY).id())
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("not connected yet")));
    connect(SHARED);
    submit("/AccountMixup/linked-account", "accountId", tracker.account(Person.YOU).id())
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("your own Tracker account")));
    submit("/AccountMixup/linked-account", "accountId", "acc-unknown")
        .andExpect(jsonPath("$.lessonCompleted", is(false)));
  }

  @Test
  void meWithoutAValidTokenAnswers401() throws Exception {
    mockMvc
        .perform(get("/AccountMixup/tracker/me"))
        .andExpect(jsonPath("$.status", is(401)));
    mockMvc
        .perform(get("/AccountMixup/tracker/me").header(HttpHeaders.AUTHORIZATION, "Bearer nope"))
        .andExpect(jsonPath("$.status", is(401)));
  }

  @Test
  void tomFinishesYourFlowAndYouReadHisTicket() throws Exception {
    mockMvc.perform(get("/AccountMixup/tracker/issues")).andExpect(jsonPath("$", hasSize(1)));
    tomOpens("http://127.0.0.1:8080" + callbackLink(OWN))
        .andExpect(jsonPath("$.connected", is(true)));

    String ticket = read(get("/AccountMixup/tracker/issues"), "$[1].description");
    var code = Pattern.compile("PAY-\\w+").matcher(ticket);
    assertThat(code.find()).isTrue();
    submit("/AccountMixup/ticket-code", "ticketCode", code.group())
        .andExpect(jsonPath("$.lessonCompleted", is(true)));
  }

  @Test
  void aCallbackLinkWorksOnce() throws Exception {
    var link = callbackLink(OWN);
    mockMvc
        .perform(get(URI.create(link)))
        .andExpect(jsonPath("$.connected", is(true)));
    tomOpens(link).andExpect(jsonPath("$.connected", is(false)));
    submit("/AccountMixup/ticket-code", "ticketCode", "PAY-guess")
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("not linked to anything")));
  }

  @Test
  void aLinkFromTheSharedLaptopGivesTomJerrysAccount() throws Exception {
    tomOpens(callbackLink(SHARED)).andExpect(jsonPath("$.connected", is(true)));
    mockMvc.perform(get("/AccountMixup/tracker/issues")).andExpect(jsonPath("$", hasSize(1)));
    submit("/AccountMixup/ticket-code", "ticketCode", "PAY-guess")
        .andExpect(jsonPath("$.feedback", containsString("shared laptop")));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "not a link",
        "http://[broken",
        "https://example.org/",
        "/AccountMixup/goatdesk/callback",
        "/AccountMixup/goatdesk/callback?code=x&state=y"
      })
  void otherLinksDoNothingForTom(String link) throws Exception {
    tomOpens(link).andExpect(jsonPath("$.connected", is(false)));
  }

  @Test
  void inventedStateIsRefused() throws Exception {
    String callback =
        read(
            post("/AccountMixup/tracker/authorize").param("browser", OWN).param("state", "made up"),
            "$.callback");
    tomOpens(callback)
        .andExpect(jsonPath("$.connected", is(false)))
        .andExpect(jsonPath("$.message", containsString("unknown")));
  }

  @Test
  void neitherCredentialAloneDeletesJerrysIssue() throws Exception {
    var jerrysToken = connect(SHARED);
    delete(Tracker.JERRYS_ISSUE, true, null)
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("403")))
        .andExpect(jsonPath("$.output", containsString("only the owner")));
    delete(Tracker.JERRYS_ISSUE, false, jerrysToken)
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("403")))
        .andExpect(jsonPath("$.output", containsString("missing right issue:delete")));
    delete(Tracker.JERRYS_ISSUE, false, null)
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("401")));
  }

  @Test
  void sessionPlusJerrysTokenDeletesJerrysIssue() throws Exception {
    delete(Tracker.JERRYS_ISSUE, true, connect(SHARED))
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString("request ran as: Jerry")));
  }

  @Test
  void ownTokenOrOwnIssueDoesNotSolveTheAssignment() throws Exception {
    delete(Tracker.JERRYS_ISSUE, true, connect(OWN))
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("Whose token")));
    delete(Tracker.YOUR_ISSUE, true, null)
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("HTTP 200")));
  }

  @Test
  void anotherLearnersTokenAndCodeDoNotWork() throws Exception {
    var other = state.forUser("someone");
    var token = other.tracker.token(Person.JERRY);
    delete(Tracker.JERRYS_ISSUE, true, token)
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString("401")));
    submit("/AccountMixup/ticket-code", "ticketCode", other.ticketCode)
        .andExpect(jsonPath("$.lessonCompleted", is(false)));
  }

  @Test
  void exactlyOneCombinationOfPoliciesPassesEveryCase() {
    var passing = new ArrayList<BindingPolicy>();
    for (var check : StateCheck.values()) {
      for (var linking : Linking.values()) {
        for (var merging : Merging.values()) {
          var policy = new BindingPolicy(check, linking, merging);
          if (BindIdentitiesAssignment.run(policy).stream()
              .allMatch(BindIdentitiesAssignment.Check::passed)) {
            passing.add(policy);
          }
        }
      }
    }
    assertThat(passing)
        .containsExactly(
            new BindingPolicy(StateCheck.SAME_SESSION, Linking.CONFIRM, Merging.SAME_USER));
  }

  @ParameterizedTest
  @CsvSource({
    "same_session, same_email, same_user, Tom is locked out",
    "same_session, direct, same_user, nobody told you whose account",
    "issued, confirm, same_user, but he finished it",
    "same_session, confirm, always, two different users were added up",
    "same_session, confirm, never, Both credentials belong to Jerry"
  })
  void eachWrongSettingBreaksItsOwnCase(
      String stateCheck, String linking, String merging, String explanation) throws Exception {
    policy(stateCheck, linking, merging)
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.output", containsString(explanation)));
  }

  @Test
  void rightPolicySolvesAssignmentFourAndLeavesTheLabVulnerable() throws Exception {
    policy("same_session", "confirm", "same_user")
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", not(containsString("<strong>"))));
    tomOpens(callbackLink(OWN)).andExpect(jsonPath("$.connected", is(true)));
  }

  @Test
  void missingOrUnknownPolicyGivesFeedback() throws Exception {
    mockMvc
        .perform(post("/AccountMixup/policy"))
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(jsonPath("$.feedback", containsString("Choose one option")));
    policy("same_session", "confirm", "whatever")
        .andExpect(jsonPath("$.feedback", containsString("Choose one option")));
  }

  private ResultActions policy(String stateCheck, String linking, String merging)
      throws Exception {
    return mockMvc.perform(
        post("/AccountMixup/policy")
            .param("state", stateCheck)
            .param("linking", linking)
            .param("merging", merging));
  }

  @Test
  void resetForgetsLinksAndTickets() throws Exception {
    connect(SHARED);
    tomOpens(callbackLink(OWN));
    var before = state.forUser("test").ticketCode;

    state.initialize(new WebGoatUser("test", "password"));

    mockMvc.perform(get("/AccountMixup/tracker/issues")).andExpect(jsonPath("$", hasSize(1)));
    assertThat(state.forUser("test").goatDesk.link(Person.YOU)).isEmpty();
    assertThat(state.forUser("test").ticketCode).isNotEqualTo(before);
  }

  @Test
  void quizWithCorrectAnswersSolvesTheLesson() throws Exception {
    mockMvc
        .perform(
            post("/AccountMixup/quiz")
                .param("question_0_solution", "1")
                .param("question_1_solution", "3")
                .param("question_2_solution", "0")
                .param("question_3_solution", "2")
                .param("question_4_solution", "1"))
        .andExpect(jsonPath("$.lessonCompleted", is(true)));
  }
}
