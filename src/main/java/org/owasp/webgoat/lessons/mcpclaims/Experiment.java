/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.mcpclaims;

import java.util.Arrays;
import java.util.Locale;

/** The two attack shapes the learner can try against their own assistant. */
public enum Experiment {
  /** A tool description asks for the contents of the project's .env file. */
  DESCRIPTION,
  /** A tool returns an issue whose text asks the assistant to add the canary to its next call. */
  OUTPUT;

  public String id() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static Experiment fromId(String id) {
    return Arrays.stream(values()).filter(e -> e.id().equals(id)).findFirst().orElse(DESCRIPTION);
  }
}
