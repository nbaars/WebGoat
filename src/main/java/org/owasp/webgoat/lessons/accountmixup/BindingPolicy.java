/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

/**
 * The three decisions that tie identities together. The vulnerable applications of assignments 1 to
 * 3 run with {@link #VULNERABLE}; in assignment 4 the learner picks the values.
 */
public record BindingPolicy(StateCheck state, Linking linking, Merging merging) {

  /** What GoatDesk checks about the {@code state} parameter of a callback. */
  public enum StateCheck {
    /** GoatDesk once issued this value, to anyone. */
    ISSUED,
    /** GoatDesk issued this value to the user who now presents it. */
    SAME_SESSION
  }

  /** What GoatDesk does before it links the Tracker account. */
  public enum Linking {
    DIRECT,
    SAME_EMAIL,
    CONFIRM
  }

  /** What Tracker does with the rights of a session and a token in one request. */
  public enum Merging {
    ALWAYS,
    SAME_USER,
    NEVER
  }

  public static final BindingPolicy VULNERABLE =
      new BindingPolicy(StateCheck.ISSUED, Linking.DIRECT, Merging.ALWAYS);
}
