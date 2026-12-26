/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import org.owasp.webgoat.lessons.revokedrole.TokenService.RejectedException;
import org.owasp.webgoat.lessons.revokedrole.TokenService.Tokens;

/** The two ways to get a new token. */
enum Route {
  LOGIN {
    @Override
    Tokens newToken(TokenService service, String user, Tokens before) {
      return service.login(user);
    }
  },
  REFRESH {
    @Override
    Tokens newToken(TokenService service, String user, Tokens before) throws RejectedException {
      return service.refresh(before.accessToken(), before.refreshToken());
    }
  };

  /** Asks for a new token, for a user who already has the tokens in {@code before}. */
  abstract Tokens newToken(TokenService service, String user, Tokens before)
      throws RejectedException;

  /** Logs in and gets a second token along this route. Empty when the service refuses. */
  String newToken(TokenService service, String user) {
    try {
      return newToken(service, user, service.login(user)).accessToken();
    } catch (RejectedException e) {
      return "";
    }
  }
}
