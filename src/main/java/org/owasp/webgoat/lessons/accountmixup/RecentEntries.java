/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import java.util.LinkedHashMap;
import java.util.Map;

/** A map that keeps its newest entries, so repeated clicks do not grow the lesson's state. */
class RecentEntries<K, V> extends LinkedHashMap<K, V> {

  private static final int MAX_ENTRIES = 100;

  @Override
  protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
    return size() > MAX_ENTRIES;
  }
}
