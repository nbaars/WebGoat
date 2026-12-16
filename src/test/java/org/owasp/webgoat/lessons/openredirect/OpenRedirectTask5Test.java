/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.openredirect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.owasp.webgoat.container.plugins.LessonTest;
import org.owasp.webgoat.lessons.openredirect.OpenRedirectOAuthState.Flow;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

class OpenRedirectTask5Test extends LessonTest {

  private static final String WEBWOLF = "http://webwolf.example:9090/WebWolf/landing";

  @Autowired private OpenRedirectOAuthState state;

  /** Runs the GoatShop login and returns the Location the callback redirects to. */
  private String login(String authenticatePath, String callback) throws Exception {
    mockMvc
        .perform(get(authenticatePath).param("callback", callback))
        .andExpect(status().isFound())
        .andExpect(redirectedUrl("/OpenRedirect/oauth/provider/login"));
    mockMvc
        .perform(get("/OpenRedirect/oauth/provider/login"))
        .andExpect(status().isOk())
        .andExpect(
            result -> assertThat(result.getResponse().getContentAsString()).contains("Allow"));
    var callbackUrl =
        mockMvc
            .perform(post("/OpenRedirect/oauth/provider/approve"))
            .andExpect(status().isFound())
            .andReturn()
            .getResponse()
            .getRedirectedUrl();
    assertThat(callbackUrl).startsWith("/OpenRedirect/oauth/callback?code=");
    return mockMvc
        .perform(get(callbackUrl))
        .andExpect(status().isFound())
        .andReturn()
        .getResponse()
        .getHeader(HttpHeaders.LOCATION);
  }

  private static String token(String location) {
    return location.substring(location.indexOf("access_token=") + "access_token=".length());
  }

  @Test
  void callbackIsStoredUnvalidatedAndGetsTheToken() throws Exception {
    var location = login("/OpenRedirect/oauth/authenticate/goatprovider", WEBWOLF);

    assertThat(location).startsWith(WEBWOLF + "?access_token=");
    assertThat(token(location)).matches("[A-Za-z0-9_-]{22}");
  }

  @Test
  void stolenTokenWorksOnTheApiAndSolvesTask5() throws Exception {
    var token = token(login("/OpenRedirect/oauth/authenticate/goatprovider", WEBWOLF));

    mockMvc
        .perform(get("/OpenRedirect/oauth/api/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user", is("test")));
    mockMvc
        .perform(post("/OpenRedirect/task5").param("token", token))
        .andExpect(jsonPath("$.lessonCompleted", is(true)));
  }

  @Test
  void apiRejectsUnknownOrMissingTokens() throws Exception {
    mockMvc
        .perform(get("/OpenRedirect/oauth/api/me").header("Authorization", "Bearer nope"))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/OpenRedirect/oauth/api/me")).andExpect(status().isUnauthorized());
  }

  @Test
  void tokenOfTheLegitimateLoginDoesNotCount() throws Exception {
    var location =
        login("/OpenRedirect/oauth/authenticate/goatprovider", "/WebGoat/OpenRedirect/oauth/done");
    assertThat(location).startsWith("/WebGoat/OpenRedirect/oauth/done?access_token=");

    mockMvc
        .perform(post("/OpenRedirect/task5").param("token", token(location)))
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(
            jsonPath("$.feedback", is(messages.getMessage("openredirect.failure5.not-leaked"))));
  }

  @Test
  void tokenOfAnotherUserFails() throws Exception {
    state.startLogin("someone-else", Flow.UNCHECKED, WEBWOLF);
    var code = state.approve("someone-else").orElseThrow();
    var grant = state.exchange("someone-else", code, cb -> true).orElseThrow();

    mockMvc
        .perform(post("/OpenRedirect/task5").param("token", grant.token()))
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(
            jsonPath("$.feedback", is(messages.getMessage("openredirect.failure5.other-user"))));
  }

  @Test
  void codeCanBeUsedOnlyOnce() throws Exception {
    mockMvc.perform(
        get("/OpenRedirect/oauth/authenticate/goatprovider").param("callback", WEBWOLF));
    var callbackUrl =
        mockMvc
            .perform(post("/OpenRedirect/oauth/provider/approve"))
            .andReturn()
            .getResponse()
            .getRedirectedUrl();
    mockMvc.perform(get(callbackUrl)).andExpect(status().isFound());
    mockMvc.perform(get(callbackUrl)).andExpect(status().isBadRequest());
  }

  @Test
  void prefixCheckRejectsAPlainExternalCallback() throws Exception {
    mockMvc
        .perform(get("/OpenRedirect/oauth/v2/authenticate/goatprovider").param("callback", WEBWOLF))
        .andExpect(status().isBadRequest());
  }

  @Test
  void protocolRelativeCallbackBypassesThePrefixCheck() throws Exception {
    var location =
        login(
            "/OpenRedirect/oauth/v2/authenticate/goatprovider",
            "//webwolf.example:9090/WebWolf/landing");
    assertThat(location).startsWith("//webwolf.example:9090/WebWolf/landing?access_token=");

    mockMvc
        .perform(post("/OpenRedirect/task5b").param("token", token(location)))
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString("rejected")));
  }

  @Test
  void userinfoCallbackBypassesThePrefixCheck() throws Exception {
    var location =
        login(
            "/OpenRedirect/oauth/v2/authenticate/goatprovider",
            "http://localhost@webwolf.example:9090/WebWolf/landing");

    mockMvc
        .perform(post("/OpenRedirect/task5b").param("token", token(location)))
        .andExpect(jsonPath("$.lessonCompleted", is(true)))
        .andExpect(jsonPath("$.output", containsString("userinfo")));
  }

  @Test
  void task5TokenDoesNotSolveTask5b() throws Exception {
    var token = token(login("/OpenRedirect/oauth/authenticate/goatprovider", WEBWOLF));

    mockMvc
        .perform(post("/OpenRedirect/task5b").param("token", token))
        .andExpect(jsonPath("$.lessonCompleted", is(false)))
        .andExpect(
            jsonPath("$.feedback", is(messages.getMessage("openredirect.failure5.other-flow"))));
  }
}
