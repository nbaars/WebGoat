/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.Linking;
import org.owasp.webgoat.lessons.accountmixup.BindingPolicy.StateCheck;

/** GoatDesk, a helpdesk that can copy your tickets to your Tracker account. The OAuth client. */
class GoatDesk {

  enum Outcome {
    LINKED,
    UNKNOWN_STATE,
    OTHER_SESSION,
    INVALID_CODE,
    OTHER_EMAIL,
    CANCELLED
  }

  /** The Tracker account behind a GoatDesk user, and the token GoatDesk uses for it. */
  record Link(Person trackerUser, String token) {}

  private final BindingPolicy policy;
  private final Tracker tracker;
  private final Map<String, Person> states = new RecentEntries<>();
  private final Map<Person, Link> links = new EnumMap<>(Person.class);

  GoatDesk(BindingPolicy policy, Tracker tracker) {
    this.policy = policy;
    this.tracker = tracker;
  }

  static String email(Person person, Tracker tracker) {
    // Tom uses another address at Tracker than at GoatDesk; the others use the same one.
    return person == Person.TOM ? "tom@goatdesk.example" : tracker.account(person).email();
  }

  /** Starts a connect flow for the logged-in user and remembers who started it. */
  String startConnect(Person user) {
    var state = Tracker.random();
    states.put(state, user);
    return state;
  }

  /**
   * Finishes a connect flow in the session of {@code user}.
   *
   * @param confirm the user's answer when GoatDesk shows the Tracker account and asks
   */
  Outcome callback(Person user, String state, String code, Predicate<Person> confirm) {
    var startedBy = states.remove(state);
    if (startedBy == null) {
      return Outcome.UNKNOWN_STATE;
    }
    // With StateCheck.ISSUED, GoatDesk knows who started the flow and does nothing with it.
    if (policy.state() == StateCheck.SAME_SESSION && startedBy != user) {
      return Outcome.OTHER_SESSION;
    }
    var token = tracker.exchange(code);
    if (token.isEmpty()) {
      return Outcome.INVALID_CODE;
    }
    var trackerUser = tracker.owner(token.get()).orElseThrow();
    if (policy.linking() == Linking.SAME_EMAIL
        && !email(user, tracker).equals(tracker.account(trackerUser).email())) {
      return Outcome.OTHER_EMAIL;
    }
    if (policy.linking() == Linking.CONFIRM && !confirm.test(trackerUser)) {
      return Outcome.CANCELLED;
    }
    links.put(user, new Link(trackerUser, token.get()));
    return Outcome.LINKED;
  }

  Optional<Link> link(Person user) {
    return Optional.ofNullable(links.get(user));
  }

  /** A new ticket of this user. GoatDesk copies it to the linked Tracker account. */
  void fileTicket(Person user, Tracker.Issue ticket) {
    link(user).ifPresent(link -> tracker.create(link.trackerUser(), ticket));
  }
}
