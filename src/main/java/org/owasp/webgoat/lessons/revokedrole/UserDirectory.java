/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The back office's user directory: the only place that knows which roles somebody has right now.
 * Sam and Olga have the role themselves, Tina has it through her team.
 */
class UserDirectory {

  static final String REFUND_APPROVER = "refund-approver";
  static final String CLERK = "clerk";
  static final String SAM = "sam";
  static final String TINA = "tina";
  static final String OLGA = "olga";

  private final Map<String, Set<String>> ownRoles = new HashMap<>();
  private final Map<String, Set<String>> teamRoles = new HashMap<>();

  UserDirectory() {
    ownRoles.put(SAM, new TreeSet<>(Set.of(CLERK, REFUND_APPROVER)));
    ownRoles.put(TINA, new TreeSet<>(Set.of(CLERK)));
    teamRoles.put(TINA, new TreeSet<>(Set.of(REFUND_APPROVER)));
    ownRoles.put(OLGA, new TreeSet<>(Set.of(CLERK, REFUND_APPROVER)));
  }

  Set<String> rolesOf(String user) {
    var roles = new TreeSet<>(ownRoles.getOrDefault(user, Set.of()));
    roles.addAll(teamRoles.getOrDefault(user, Set.of()));
    return roles;
  }

  void removeRole(String user, String role) {
    ownRoles.getOrDefault(user, new TreeSet<>()).remove(role);
  }

  void leaveTeam(String user) {
    teamRoles.remove(user);
  }
}
