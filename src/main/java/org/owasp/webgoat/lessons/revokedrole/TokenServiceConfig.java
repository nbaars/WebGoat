/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

/**
 * How a {@link TokenService} decides which roles a new token gets. The assignments, the fix form and
 * the broken builds for the contract test are all the same service with another configuration.
 *
 * @param rolesInToken false keeps the roles out of the token and only in the session record
 * @param dropAllRoles true issues tokens without any role, for a "fix" that locks everybody out
 */
record TokenServiceConfig(
    RefreshRoles refresh,
    LoginRoles login,
    int lifetimeMinutes,
    boolean rolesInToken,
    RefundCheck refundCheck,
    boolean dropAllRoles) {

  static final int SHORT_LIFETIME = 5;

  /** Where the roles of a refreshed token come from. */
  enum RefreshRoles {
    COPY_TOKEN,
    SESSION_RECORD,
    COPY_TOKEN_END_SESSION_ON_REVOKE,
    DIRECTORY
  }

  /** Where the roles come from when somebody logs in who still has an open session. */
  enum LoginRoles {
    REUSE_SESSION,
    DIRECTORY
  }

  /** What the refund API looks at when it decides whether a request is allowed. */
  enum RefundCheck {
    TOKEN_CLAIM,
    SESSION_RECORD,
    DIRECTORY
  }

  /** A service with short-lived tokens that carry their roles, and an API that trusts them. */
  static TokenServiceConfig of(RefreshRoles refresh, LoginRoles login) {
    return new TokenServiceConfig(
        refresh, login, SHORT_LIFETIME, true, RefundCheck.TOKEN_CLAIM, false);
  }

  static TokenServiceConfig safe() {
    return of(RefreshRoles.DIRECTORY, LoginRoles.DIRECTORY);
  }

  TokenServiceConfig withLifetimeMinutes(int minutes) {
    return new TokenServiceConfig(
        refresh, login, minutes, rolesInToken, refundCheck, dropAllRoles);
  }

  TokenServiceConfig withRolesOnlyInSession() {
    return new TokenServiceConfig(
        refresh, login, lifetimeMinutes, false, RefundCheck.SESSION_RECORD, dropAllRoles);
  }

  TokenServiceConfig withLiveRefundCheck() {
    return new TokenServiceConfig(
        refresh, login, lifetimeMinutes, rolesInToken, RefundCheck.DIRECTORY, dropAllRoles);
  }

  TokenServiceConfig withoutAnyRoles() {
    return new TokenServiceConfig(
        refresh, login, lifetimeMinutes, rolesInToken, refundCheck, true);
  }
}
