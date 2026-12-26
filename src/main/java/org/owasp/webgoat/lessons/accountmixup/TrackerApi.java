/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/** The parts of Tracker that the learner uses next to the assignments. */
@RestController
@RequiredArgsConstructor
public class TrackerApi {

  /** The browser that opens Tracker's consent page, and with it who is signed in there. */
  public enum Browser {
    SHARED_LAPTOP(Person.JERRY),
    OWN_LAPTOP(Person.YOU);

    final Person signedIn;

    Browser(Person signedIn) {
      this.signedIn = signedIn;
    }
  }

  private final MixupState state;

  /** The consent page shows initials only, so the user cannot tell which account this is. */
  @GetMapping("/AccountMixup/tracker/consent")
  public Map<String, String> consent(
      @CurrentUsername String username, @RequestParam Browser browser) {
    var name = state.forUser(username).tracker.account(browser.signedIn).name();
    return Map.of("initial", name.substring(0, 1).toUpperCase());
  }

  /** The user clicks Allow: Tracker sends the browser back to GoatDesk with a code. */
  @PostMapping("/AccountMixup/tracker/authorize")
  public Map<String, String> authorize(
      HttpServletRequest request,
      @CurrentUsername String username,
      @RequestParam Browser browser,
      @RequestParam(name = "state") String stateParameter) {
    var lab = state.forUser(username);
    synchronized (lab) {
      var callback =
          UriComponentsBuilder.fromPath(request.getContextPath() + GoatDeskApi.CALLBACK)
              .queryParam("code", lab.tracker.authorize(browser.signedIn))
              .queryParam("state", "{state}")
              .encode()
              .buildAndExpand(stateParameter)
              .toUriString();
      return Map.of("callback", callback);
    }
  }

  @GetMapping("/AccountMixup/tracker/me")
  public Map<String, Object> me(
      @CurrentUsername String username,
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
    var lab = state.forUser(username);
    synchronized (lab) {
      var body = new LinkedHashMap<String, Object>();
      var token = bearer(authorization);
      var person = token == null ? null : lab.tracker.owner(token).orElse(null);
      if (person == null) {
        body.put("status", 401);
        body.put("error", "invalid or missing token");
        return body;
      }
      var account = lab.tracker.account(person);
      body.put("status", 200);
      body.put("account_id", account.id());
      body.put("name", account.name());
      body.put("email", account.email());
      return body;
    }
  }

  /** The issues in the learner's own Tracker account. */
  @GetMapping("/AccountMixup/tracker/issues")
  public List<Tracker.Issue> issues(@CurrentUsername String username) {
    var lab = state.forUser(username);
    synchronized (lab) {
      return lab.tracker.issues(Person.YOU);
    }
  }

  /** The token of an Authorization header, or null when there is none. */
  static String bearer(String authorization) {
    if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
      return null;
    }
    var token = authorization.substring(7).trim();
    return token.isEmpty() ? null : token;
  }
}
