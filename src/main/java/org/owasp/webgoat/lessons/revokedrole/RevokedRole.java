/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import org.owasp.webgoat.container.lessons.Category;
import org.owasp.webgoat.container.lessons.Lesson;
import org.owasp.webgoat.container.lessons.LessonTags;
import org.owasp.webgoat.container.lessons.Level;
import org.owasp.webgoat.container.lessons.Topic;
import org.springframework.stereotype.Component;

/**
 * "The role that wouldn't leave": an admin revokes a role, but the token service copies the old
 * rights into every new token.
 */
@LessonTags(
    level = Level.INTERMEDIATE,
    topics = {Topic.ACCESS_CONTROL, Topic.AUTHENTICATION})
@Component
public class RevokedRole extends Lesson {

  @Override
  public Category getDefaultCategory() {
    return Category.BROKEN_ACCESS_CONTROL;
  }

  @Override
  public String getTitle() {
    return "revokedrole.title";
  }
}
