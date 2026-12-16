/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.openredirect;

import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.owasp.webgoat.container.lessons.Initializable;
import org.owasp.webgoat.container.users.WebGoatUser;
import org.springframework.stereotype.Component;

/**
 * Per-user state of the fake GoatShop / GoatID login flow of Task 5 and 5b: the callback a user
 * started a login with, the one-time code of the provider and the GoatShop access tokens that were
 * issued.
 *
 * <p>The access tokens only work for {@code /OpenRedirect/oauth/api/me} and the Task 5 assignments.
 * They are random values and never grant access to WebGoat itself.
 */
@Component
public class OpenRedirectOAuthState implements Initializable {

  /** The two versions of GoatShop's login endpoint. */
  public enum Flow {
    /** Task 5: the callback is not checked at all. */
    UNCHECKED,
    /** Task 5b: the callback is checked with a naive prefix check. */
    PREFIX_CHECK
  }

  /** A token GoatShop issued, and where it sent the browser with it. */
  public record Grant(
      String username, Flow flow, String token, String callback, boolean deliveredExternally) {}

  private record Pending(Flow flow, String callback) {}

  private static final int MAX_GRANTS_PER_USER = 5;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final Map<String, UserState> users = new ConcurrentHashMap<>();

  private static final class UserState {
    private Pending pending;
    private String code;
    private Pending codePending;
    private final Deque<Grant> grants = new ArrayDeque<>();
  }

  /** A lesson reset forgets the user's logins and tokens. */
  @Override
  public void initialize(WebGoatUser user) {
    users.remove(user.getUsername());
  }

  private UserState state(String username) {
    return users.computeIfAbsent(username, u -> new UserState());
  }

  /** Remember the callback of a login that was just started; it replaces an earlier one. */
  public void startLogin(String username, Flow flow, String callback) {
    var state = state(username);
    synchronized (state) {
      state.pending = new Pending(flow, callback);
    }
  }

  /** Whether the user has a login waiting for consent at the provider. */
  public boolean hasPendingLogin(String username) {
    var state = state(username);
    synchronized (state) {
      return state.pending != null;
    }
  }

  /**
   * The provider approved the login: issue a one-time authorization code.
   *
   * @return the code, or empty if no login was started
   */
  public Optional<String> approve(String username) {
    var state = state(username);
    synchronized (state) {
      if (state.pending == null) {
        return Optional.empty();
      }
      state.code = randomValue();
      state.codePending = state.pending;
      state.pending = null;
      return Optional.of(state.code);
    }
  }

  /**
   * GoatShop exchanges the code for a GoatShop access token. The code can be used once.
   *
   * @param external decides, for the stored callback, whether the token leaves GoatShop
   * @return the new grant, or empty if the code is not the one the provider issued to this user
   */
  public Optional<Grant> exchange(
      String username, String code, Predicate<String> external) {
    var state = state(username);
    synchronized (state) {
      if (code == null || state.code == null || !state.code.equals(code)) {
        return Optional.empty();
      }
      var pending = state.codePending;
      state.code = null;
      state.codePending = null;
      var grant =
          new Grant(
              username,
              pending.flow(),
              randomValue(),
              pending.callback(),
              external.test(pending.callback()));
      state.grants.addFirst(grant);
      while (state.grants.size() > MAX_GRANTS_PER_USER) {
        state.grants.removeLast();
      }
      return Optional.of(grant);
    }
  }

  /** Look up a token, whichever user it was issued to. */
  public Optional<Grant> findToken(String token) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    for (var state : users.values()) {
      synchronized (state) {
        for (var grant : state.grants) {
          if (grant.token().equals(token)) {
            return Optional.of(grant);
          }
        }
      }
    }
    return Optional.empty();
  }

  private static String randomValue() {
    byte[] bytes = new byte[16];
    RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
