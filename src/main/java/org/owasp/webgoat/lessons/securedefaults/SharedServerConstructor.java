/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import java.util.Set;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.Constructor;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * SnakeYAML's {@link Constructor}, except that it only resolves a short list of harmless classes.
 *
 * <p>WebGoat runs as a shared server in workshops. With {@code tag -> true} SnakeYAML creates any
 * class on the classpath and calls its setters, and the classpath of WebGoat has well-known gadget
 * classes. This keeps the lesson's point (the document chooses the class) without handing one
 * student the server of everybody else. A real application with {@code tag -> true} has no such
 * list.
 */
class SharedServerConstructor extends Constructor {

  static final Set<String> HARMLESS_JDK_CLASSES =
      Set.of("java.net.URI", "java.util.Date", "java.lang.StringBuilder", "java.util.UUID");

  SharedServerConstructor(LoaderOptions options) {
    super(Object.class, options);
  }

  @Override
  protected Class<?> getClassForName(String name) throws ClassNotFoundException {
    if (!allowed(name)) {
      throw new BlockedClassException(name);
    }
    return super.getClassForName(name);
  }

  static boolean allowed(String name) {
    return Canary.class.getName().equals(name) || HARMLESS_JDK_CLASSES.contains(name);
  }

  /** Thrown for a class the import would create in a real application but WebGoat refuses. */
  static class BlockedClassException extends YAMLException {
    private final String className;

    BlockedClassException(String className) {
      super("WebGoat does not create " + className + " on this shared server");
      this.className = className;
    }

    String className() {
      return className;
    }
  }
}
