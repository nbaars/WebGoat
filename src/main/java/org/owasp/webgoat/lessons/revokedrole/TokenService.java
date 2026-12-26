/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.SecureRandom;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.LoginRoles;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.RefreshRoles;

/**
 * PetBuddy's token service, together with the refund API that trusts its tokens. It has its own
 * signing key, user directory and clock. The clock only moves when somebody uses the service, so a
 * learner never has to wait for a token to expire.
 *
 * <p>Every token is genuine and belongs to the right user. Depending on the {@link
 * TokenServiceConfig}, a new token gets the roles the user has now, or deliberately the roles they
 * used to have.
 */
class TokenService {

  static final Instant START = Instant.parse("2026-01-05T09:00:00Z");
  private static final int MAX_SESSIONS = 20;

  private final TokenServiceConfig config;
  private final UserDirectory directory = new UserDirectory();
  private final Map<String, Session> sessions = new LinkedHashMap<>();
  private final byte[] key = new byte[32];
  private Instant now = START;

  TokenService(TokenServiceConfig config) {
    this.config = config;
    new SecureRandom().nextBytes(key);
  }

  /** The answer to a login or a refresh. */
  record Tokens(String accessToken, String refreshToken) {}

  /** The content of a token with a valid signature. It can be expired. */
  record AccessToken(
      String user, String sessionId, Instant issuedAt, Instant expiresAt, Set<String> roles) {}

  /** The service refuses the request: HTTP 401. */
  static class RejectedException extends Exception {
    RejectedException(String message) {
      super(message);
    }
  }

  private static final class Session {
    private final String id = UUID.randomUUID().toString();
    private final String user;
    private String refreshToken;
    private Instant expiresAt;
    private Set<String> roles;

    private Session(String user) {
      this.user = user;
    }
  }

  Instant now() {
    return now;
  }

  UserDirectory directory() {
    return directory;
  }

  void advance(Duration duration) {
    now = now.plus(duration);
  }

  Tokens login(String user) {
    tick();
    if (config.login() == LoginRoles.REUSE_SESSION) {
      for (var session : sessions.values()) {
        if (session.user.equals(user) && now.isBefore(session.expiresAt)) {
          return issue(session, session.roles);
        }
      }
    }
    if (sessions.size() >= MAX_SESSIONS) {
      sessions.remove(sessions.keySet().iterator().next());
    }
    var session = new Session(user);
    sessions.put(session.id, session);
    return issue(session, directory.rolesOf(user));
  }

  /** The access token may be expired, that is what a refresh is for. */
  Tokens refresh(String accessToken, String refreshToken) throws RejectedException {
    tick();
    var token = read(accessToken);
    var session = sessions.get(token.sessionId());
    if (session == null) {
      throw new RejectedException("the session has ended");
    }
    if (!session.refreshToken.equals(refreshToken)) {
      throw new RejectedException("this is not the current refresh token of this session");
    }
    var roles =
        switch (config.refresh()) {
          case COPY_TOKEN, COPY_TOKEN_END_SESSION_ON_REVOKE -> token.roles();
          case SESSION_RECORD -> session.roles;
          case DIRECTORY -> directory.rolesOf(session.user);
        };
    return issue(session, roles);
  }

  void logout(String user) {
    tick();
    endSessions(user);
  }

  /** An admin removes the role from this user. */
  void revokeRole(String user, String role) {
    tick();
    directory.removeRole(user, role);
    if (config.refresh() == RefreshRoles.COPY_TOKEN_END_SESSION_ON_REVOKE) {
      endSessions(user);
    }
  }

  /** The user moves to another team and loses the roles of the old one. */
  void leaveTeam(String user) {
    tick();
    directory.leaveTeam(user);
  }

  /**
   * The refund API. Returns the token when the request is authenticated and allowed, and null when
   * the user does not have the role (HTTP 403).
   */
  AccessToken approveRefund(String accessToken) throws RejectedException {
    var token = read(accessToken);
    if (!now.isBefore(token.expiresAt())) {
      throw new RejectedException("the access token has expired");
    }
    var session = sessions.get(token.sessionId());
    var roles =
        switch (config.refundCheck()) {
          case TOKEN_CLAIM -> token.roles();
          case SESSION_RECORD -> session == null ? Set.<String>of() : session.roles;
          case DIRECTORY -> directory.rolesOf(token.user());
        };
    return roles.contains(UserDirectory.REFUND_APPROVER) ? token : null;
  }

  AccessToken read(String accessToken) throws RejectedException {
    try {
      var jwt = SignedJWT.parse(accessToken == null ? "" : accessToken);
      if (!jwt.verify(new MACVerifier(key))) {
        throw new RejectedException("the signature is not valid");
      }
      var claims = jwt.getJWTClaimsSet();
      var roles = claims.getStringListClaim("roles");
      return new AccessToken(
          claims.getSubject(),
          claims.getStringClaim("sid"),
          claims.getIssueTime().toInstant(),
          claims.getExpirationTime().toInstant(),
          roles == null ? Set.of() : new TreeSet<>(roles));
    } catch (ParseException | JOSEException e) {
      throw new RejectedException("this is not a complete access token");
    }
  }

  private Tokens issue(Session session, Set<String> roles) {
    session.roles = config.dropAllRoles() ? Set.of() : Set.copyOf(roles);
    session.expiresAt = now.plus(Duration.ofMinutes(config.lifetimeMinutes()));
    session.refreshToken = UUID.randomUUID().toString();
    var claims =
        new JWTClaimsSet.Builder()
            .subject(session.user)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(session.expiresAt))
            .claim("sid", session.id);
    if (config.rolesInToken()) {
      claims.claim("roles", List.copyOf(new TreeSet<>(session.roles)));
    }
    var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims.build());
    try {
      jwt.sign(new MACSigner(key));
    } catch (JOSEException e) {
      throw new IllegalStateException("Cannot sign a token", e);
    }
    return new Tokens(jwt.serialize(), session.refreshToken);
  }

  private void endSessions(String user) {
    sessions.values().removeIf(session -> session.user.equals(user));
  }

  /** Every event gets its own second, so a token is clearly issued before or after a revocation. */
  private void tick() {
    now = now.plusSeconds(1);
  }
}
