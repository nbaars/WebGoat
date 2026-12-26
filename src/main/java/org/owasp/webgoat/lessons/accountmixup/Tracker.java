/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.Merging;

/**
 * Tracker, a fictional issue tracker with its own accounts. It is an OAuth authorization server
 * (one-time codes, opaque tokens) and an API that accepts a session, a bearer token, or both.
 */
class Tracker {

  static final String JERRYS_ISSUE = "TRK-207";
  static final String YOUR_ISSUE = "TRK-101";

  enum Right {
    READ("issue:read"),
    CREATE("issue:create"),
    DELETE("issue:delete");

    final String scope;

    Right(String scope) {
      this.scope = scope;
    }
  }

  /** What GoatDesk asks for when it connects: enough to copy tickets, not enough to delete. */
  static final Set<Right> GOATDESK_SCOPE = Set.of(Right.READ, Right.CREATE);

  record Account(String id, String name, String email) {}

  record Issue(String id, String title, String description) {}

  /** The user a request runs as, and what that request may do. */
  record Caller(Person person, Set<Right> rights) {}

  record Response(int status, Caller caller, String message) {}

  private final Map<Person, Account> accounts = new EnumMap<>(Person.class);
  private final Map<Person, List<Issue>> issues = new EnumMap<>(Person.class);
  private final Map<String, Person> codes = new RecentEntries<>();
  private final Map<String, Person> tokens = new RecentEntries<>();

  Tracker(String username) {
    accounts.put(Person.YOU, account(username, username + "@goatdesk.example"));
    // Tom registered at Tracker with his private address, which is perfectly normal.
    accounts.put(Person.TOM, account("Tom", "tom@home.example"));
    accounts.put(Person.JERRY, account("Jerry", "jerry@goatdesk.example"));
    issues.put(Person.YOU, new ArrayList<>());
    issues.put(Person.TOM, new ArrayList<>());
    issues.put(Person.JERRY, new ArrayList<>());
    create(Person.YOU, new Issue(YOUR_ISSUE, "Order a new keyboard", "The G key is stuck."));
    create(
        Person.JERRY, new Issue(JERRYS_ISSUE, "Cheese budget 2027", "Do not delete, needs sign-off."));
  }

  private static Account account(String name, String email) {
    return new Account("acc-" + random(), name, email);
  }

  static String random() {
    return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
  }

  Account account(Person person) {
    return accounts.get(person);
  }

  List<Issue> issues(Person owner) {
    return List.copyOf(issues.get(owner));
  }

  void create(Person owner, Issue issue) {
    var list = issues.get(owner);
    list.removeIf(existing -> existing.id().equals(issue.id()));
    list.add(issue);
  }

  /** The signed-in user clicks Allow on the consent page: a one-time code for that account. */
  String authorize(Person signedIn) {
    var code = "code-" + random();
    codes.put(code, signedIn);
    return code;
  }

  /** Exchanges a code for an access token. A code works once. */
  Optional<String> exchange(String code) {
    var person = codes.remove(code);
    return person == null ? Optional.empty() : Optional.of(token(person));
  }

  String token(Person person) {
    var token = "trk_" + random() + random();
    tokens.put(token, person);
    return token;
  }

  Optional<Person> owner(String token) {
    return Optional.ofNullable(tokens.get(token));
  }

  /**
   * Decides who a request runs as. With both credentials the user comes from the token; what
   * happens to the rights of the session depends on the policy. {@link Merging#ALWAYS} is what
   * Spring Security's BearerTokenAuthenticationFilter did in 7.2.0 (CVE-2026-59458), {@link
   * Merging#SAME_USER} is the fix in 7.2.1.
   */
  Optional<Caller> authenticate(Person session, String token, Merging merging) {
    if (token == null) {
      return Optional.ofNullable(session).map(p -> new Caller(p, EnumSet.allOf(Right.class)));
    }
    var tokenUser = tokens.get(token);
    if (tokenUser == null) {
      return Optional.empty();
    }
    var rights = EnumSet.copyOf(GOATDESK_SCOPE);
    boolean merge =
        switch (merging) {
          case ALWAYS -> true;
          case SAME_USER -> session == tokenUser;
          case NEVER -> false;
        };
    if (session != null && merge) {
      rights.addAll(EnumSet.allOf(Right.class));
    }
    return Optional.of(new Caller(tokenUser, rights));
  }

  /** Deletes an issue: only its owner may do that, and only with the right to delete. */
  Response delete(String issueId, Person session, String token, Merging merging) {
    var caller = authenticate(session, token, merging).orElse(null);
    if (caller == null) {
      return new Response(401, null, "no valid session or token");
    }
    if (!caller.rights().contains(Right.DELETE)) {
      return new Response(403, caller, "missing right " + Right.DELETE.scope);
    }
    if (issues.get(caller.person()).stream().noneMatch(issue -> issue.id().equals(issueId))) {
      return new Response(403, caller, "only the owner can delete " + issueId);
    }
    // The issue stays in the list, so the learner can repeat the request.
    return new Response(200, caller, issueId + " deleted");
  }
}
