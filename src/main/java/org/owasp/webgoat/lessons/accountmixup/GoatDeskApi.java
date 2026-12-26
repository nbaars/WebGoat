/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.lessons.accountmixup.GoatDesk.Outcome;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/** GoatDesk as the learner's browser sees it, and Tom's browser, which opens any link he gets. */
@RestController
@RequiredArgsConstructor
public class GoatDeskApi {

  static final String CALLBACK = "/AccountMixup/goatdesk/callback";
  private static final int MAX_LINK_LENGTH = 2048;

  private final MixupState state;

  @PostMapping("/AccountMixup/goatdesk/connect")
  public Map<String, String> connect(@CurrentUsername String username) {
    var lab = state.forUser(username);
    synchronized (lab) {
      return Map.of("state", lab.goatDesk.startConnect(Person.YOU));
    }
  }

  /** The OAuth redirect URI, opened in the learner's own GoatDesk session. */
  @GetMapping(CALLBACK)
  public Map<String, Object> callback(
      @CurrentUsername String username,
      @RequestParam(defaultValue = "") String code,
      @RequestParam(name = "state", defaultValue = "") String stateParameter) {
    var lab = state.forUser(username);
    synchronized (lab) {
      var outcome = lab.goatDesk.callback(Person.YOU, stateParameter, code, account -> true);
      var body = new LinkedHashMap<String, Object>();
      body.put("connected", outcome == Outcome.LINKED);
      body.put("message", message(outcome));
      if (outcome == Outcome.LINKED) {
        body.put("access_token", lab.goatDesk.link(Person.YOU).orElseThrow().token());
      }
      return body;
    }
  }

  /**
   * Tom opens a link. His browser is simulated: only the lesson's own callback is recognised, and
   * nothing is fetched, so this cannot be used to make WebGoat send requests.
   */
  @PostMapping("/AccountMixup/tom/open")
  public Map<String, Object> tomOpens(
      HttpServletRequest request,
      @CurrentUsername String username,
      @RequestParam(defaultValue = "") String link) {
    String code;
    String stateParameter;
    try {
      if (link.length() > MAX_LINK_LENGTH) {
        throw new IllegalArgumentException("too long");
      }
      var uri = UriComponentsBuilder.fromUriString(link.trim()).build();
      if (!(request.getContextPath() + CALLBACK).equals(uri.getPath())) {
        return tom(false, "Tom opened your link. Nothing happened in GoatDesk.");
      }
      code = String.valueOf(uri.getQueryParams().getFirst("code"));
      stateParameter = String.valueOf(uri.getQueryParams().getFirst("state"));
    } catch (IllegalArgumentException e) {
      return tom(false, "Tom's browser says that this is not a valid link.");
    }

    var lab = state.forUser(username);
    synchronized (lab) {
      var outcome = lab.goatDesk.callback(Person.TOM, stateParameter, code, account -> true);
      if (outcome != Outcome.LINKED) {
        return tom(false, "Tom opened your link. GoatDesk told him: " + message(outcome));
      }
      lab.goatDesk.fileTicket(
          Person.TOM,
          new Tracker.Issue(
              "TRK-CONF",
              "[Confidential] Payroll export fails",
              "Copied from GoatDesk, reported by Tom. The export code is " + lab.ticketCode));
      return tom(
          true,
          "Tom opened your link. GoatDesk told him: Tracker connected. Tom shrugged and filed his"
              + " next ticket.");
    }
  }

  private static Map<String, Object> tom(boolean connected, String message) {
    return Map.of("connected", connected, "message", message);
  }

  private static String message(Outcome outcome) {
    return switch (outcome) {
      case LINKED -> "Tracker connected.";
      case INVALID_CODE -> "Tracker did not accept the code. A code works only once.";
      default -> "This connect link is unknown or was already used.";
    };
  }
}
