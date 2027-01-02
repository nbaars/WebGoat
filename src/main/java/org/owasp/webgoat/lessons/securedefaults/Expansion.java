/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Map;

/**
 * Counts the nodes of a loaded YAML document the way code that uses it would see them: an alias is
 * a shared reference, so it is counted every time it is reached. The walk stops at a cap, so a
 * document that expands to billions of nodes costs at most {@code cap} steps.
 */
final class Expansion {

  private Expansion() {}

  /** Number of nodes reached, at most {@code cap}; {@code capped} when the walk stopped early. */
  record Result(long nodes, boolean capped) {}

  static Result count(Object root, long cap) {
    var stack = new ArrayDeque<Object>();
    stack.push(root == null ? "" : root);
    long nodes = 0;
    while (!stack.isEmpty()) {
      var node = stack.pop();
      if (++nodes >= cap) {
        return new Result(nodes, true);
      }
      if (node instanceof Map<?, ?> map) {
        for (var entry : map.entrySet()) {
          push(stack, entry.getKey());
          push(stack, entry.getValue());
        }
      } else if (node instanceof Collection<?> collection) {
        for (var element : collection) {
          push(stack, element);
        }
      }
    }
    return new Result(nodes, false);
  }

  private static void push(ArrayDeque<Object> stack, Object node) {
    stack.push(node == null ? "" : node);
  }
}
