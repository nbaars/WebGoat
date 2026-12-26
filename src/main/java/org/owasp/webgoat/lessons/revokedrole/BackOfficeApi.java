/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.lessons.revokedrole.BackOffice.Lab;
import org.owasp.webgoat.lessons.revokedrole.BackOffice.Office;
import org.owasp.webgoat.lessons.revokedrole.TokenService.RejectedException;
import org.owasp.webgoat.lessons.revokedrole.TokenService.Tokens;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What Sam, the admin and the clock can do in the first two assignments. */
@RestController
@RequiredArgsConstructor
public class BackOfficeApi {

  private final BackOffice backOffice;

  @GetMapping("/RevokedRole/office")
  public Map<String, Object> office(@CurrentUsername String username, @RequestParam Lab lab) {
    return state(backOffice.forLearner(username, lab));
  }

  @PostMapping("/RevokedRole/office/login")
  public Map<String, Object> login(@CurrentUsername String username, @RequestParam Lab lab) {
    var office = backOffice.forLearner(username, lab);
    return withTokens(office, office.login());
  }

  @PostMapping("/RevokedRole/office/refresh")
  public ResponseEntity<Map<String, Object>> refresh(
      @CurrentUsername String username,
      @RequestParam Lab lab,
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
      @RequestParam(name = "refresh_token", defaultValue = "") String refreshToken) {
    var office = backOffice.forLearner(username, lab);
    try {
      return ResponseEntity.ok(
          withTokens(office, office.refresh(bearer(authorization), refreshToken)));
    } catch (RejectedException e) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
    }
  }

  @PostMapping("/RevokedRole/office/logout")
  public Map<String, Object> logout(@CurrentUsername String username, @RequestParam Lab lab) {
    var office = backOffice.forLearner(username, lab);
    office.logout();
    return state(office);
  }

  @PostMapping("/RevokedRole/office/revoke")
  public Map<String, Object> revoke(@CurrentUsername String username, @RequestParam Lab lab) {
    var office = backOffice.forLearner(username, lab);
    office.revoke();
    return state(office);
  }

  @PostMapping("/RevokedRole/office/wait")
  public Map<String, Object> waitForExpiry(
      @CurrentUsername String username, @RequestParam Lab lab) {
    var office = backOffice.forLearner(username, lab);
    office.waitForExpiry();
    return state(office);
  }

  @PostMapping("/RevokedRole/office/reset")
  public Map<String, Object> reset(@CurrentUsername String username, @RequestParam Lab lab) {
    backOffice.reset(username, lab);
    return state(backOffice.forLearner(username, lab));
  }

  static String bearer(String authorization) {
    if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
      return "";
    }
    return authorization.substring(7).trim();
  }

  private static Map<String, Object> state(Office office) {
    var body = new LinkedHashMap<String, Object>();
    body.put("now", office.now().toString());
    body.put("roles", office.samsRoles());
    body.put("revoked", office.revokedAt() != null);
    return body;
  }

  private static Map<String, Object> withTokens(Office office, Tokens tokens) {
    var body = state(office);
    body.put("access_token", tokens.accessToken());
    body.put("refresh_token", tokens.refreshToken());
    return body;
  }
}
