/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * A harmless class that only records that it was created. If the config import creates one, the
 * import created an object of a class the YAML document chose.
 */
public final class Canary {

  private static final ThreadLocal<List<String>> CREATED = new ThreadLocal<>();

  private final String createdFor;

  public Canary(String createdFor) {
    this.createdFor = createdFor;
    var created = CREATED.get();
    if (created != null) {
      created.add(createdFor);
    }
  }

  public String getCreatedFor() {
    return createdFor;
  }

  @Override
  public String toString() {
    return "Canary created for " + createdFor;
  }

  /** Runs {@code action} and collects for whom canaries were created on this thread meanwhile. */
  static <T> Watched<T> watch(Supplier<T> action) {
    var created = new ArrayList<String>();
    CREATED.set(created);
    try {
      return new Watched<>(action.get(), List.copyOf(created));
    } finally {
      CREATED.remove();
    }
  }

  record Watched<T>(T result, List<String> canaries) {}
}
