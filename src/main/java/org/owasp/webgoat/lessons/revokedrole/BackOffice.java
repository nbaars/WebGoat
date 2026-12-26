/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.owasp.webgoat.container.lessons.Initializable;
import org.owasp.webgoat.container.users.WebGoatUser;
import org.owasp.webgoat.lessons.revokedrole.TokenService.AccessToken;
import org.owasp.webgoat.lessons.revokedrole.TokenService.RejectedException;
import org.owasp.webgoat.lessons.revokedrole.TokenService.Tokens;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.LoginRoles;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.RefreshRoles;
import org.springframework.stereotype.Component;

/** The back offices of the first two assignments, in memory and separate for every learner. */
@Component
public class BackOffice implements Initializable {

  /** The two vulnerable token services. Both are wrong on purpose, each in one place. */
  enum Lab {
    /** Refresh copies the roles of the old token. Login is fine. */
    REFRESH(TokenServiceConfig.of(RefreshRoles.COPY_TOKEN, LoginRoles.DIRECTORY)),
    /** Refresh is fixed. Login continues an open session with the roles it started with. */
    LOGIN(TokenServiceConfig.of(RefreshRoles.DIRECTORY, LoginRoles.REUSE_SESSION));

    private final TokenServiceConfig config;

    Lab(TokenServiceConfig config) {
      this.config = config;
    }
  }

  private record Key(String learner, Lab lab) {}

  private final Map<Key, Office> offices = new ConcurrentHashMap<>();

  Office forLearner(String learner, Lab lab) {
    return offices.computeIfAbsent(new Key(learner, lab), k -> new Office(lab.config));
  }

  void reset(String learner, Lab lab) {
    offices.remove(new Key(learner, lab));
  }

  @Override
  public void initialize(WebGoatUser user) {
    for (var lab : Lab.values()) {
      reset(user.getUsername(), lab);
    }
  }

  /** One token service, seen by Sam and by the admin who revokes Sam's role. */
  static final class Office {
    private final TokenService service;
    private Instant revokedAt;

    private Office(TokenServiceConfig config) {
      this.service = new TokenService(config);
    }

    synchronized Instant now() {
      return service.now();
    }

    synchronized Instant revokedAt() {
      return revokedAt;
    }

    synchronized Set<String> samsRoles() {
      return service.directory().rolesOf(UserDirectory.SAM);
    }

    synchronized Tokens login() {
      return service.login(UserDirectory.SAM);
    }

    synchronized Tokens refresh(String accessToken, String refreshToken) throws RejectedException {
      return service.refresh(accessToken, refreshToken);
    }

    synchronized void logout() {
      service.logout(UserDirectory.SAM);
    }

    synchronized void revoke() {
      if (revokedAt == null) {
        service.revokeRole(UserDirectory.SAM, UserDirectory.REFUND_APPROVER);
        revokedAt = service.now();
      }
    }

    synchronized void waitForExpiry() {
      service.advance(Duration.ofMinutes(TokenServiceConfig.SHORT_LIFETIME));
    }

    synchronized AccessToken approveRefund(String accessToken) throws RejectedException {
      return service.approveRefund(accessToken);
    }

    /** True once every token from before the revocation has expired. */
    synchronized boolean oldTokensExpired() {
      return revokedAt != null
          && !service
              .now()
              .isBefore(
                  revokedAt.plus(Duration.ofMinutes(TokenServiceConfig.SHORT_LIFETIME)));
    }
  }
}
