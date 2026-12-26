/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.owasp.webgoat.container.lessons.Initializable;
import org.owasp.webgoat.container.users.WebGoatUser;
import org.springframework.stereotype.Component;

/** One GoatDesk and one Tracker per learner, in memory. */
@Component
public class MixupState implements Initializable {

  /** The vulnerable pair of applications. Callers synchronize on the lab. */
  static final class Lab {
    final Tracker tracker;
    final GoatDesk goatDesk;

    /** The secret in Tom's confidential ticket. */
    final String ticketCode = "PAY-" + Tracker.random();

    Lab(String username) {
      this.tracker = new Tracker(username);
      this.goatDesk = new GoatDesk(BindingPolicy.VULNERABLE, tracker);
    }
  }

  private final Map<String, Lab> labs = new ConcurrentHashMap<>();

  Lab forUser(String username) {
    return labs.computeIfAbsent(username, Lab::new);
  }

  @Override
  public void initialize(WebGoatUser user) {
    labs.remove(user.getUsername());
  }
}
