/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import org.owasp.webgoat.container.lessons.Category;
import org.owasp.webgoat.container.lessons.Lesson;
import org.owasp.webgoat.container.lessons.LessonTags;
import org.owasp.webgoat.container.lessons.Level;
import org.owasp.webgoat.container.lessons.Topic;
import org.springframework.stereotype.Component;

/**
 * Secure defaults you opt out of: a library or framework is secure on its default path, and a
 * constructor overload or your own bean quietly leaves that path. Three cases: Jackson's XmlMapper
 * on a plain XMLInputFactory, SnakeYAML with its safety switched off, and Spring Security filter
 * chains that replace or shadow each other.
 */
@LessonTags(
    level = Level.ADVANCED,
    topics = {Topic.CONFIGURATION, Topic.INJECTION, Topic.ACCESS_CONTROL})
@Component
public class SecureDefaults extends Lesson {

  @Override
  public Category getDefaultCategory() {
    return Category.SECURITY_MISCONFIGURATION;
  }

  @Override
  public String getTitle() {
    return "securedefaults.title";
  }
}
