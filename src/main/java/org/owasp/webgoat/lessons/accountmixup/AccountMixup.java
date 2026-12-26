/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.accountmixup;

import org.owasp.webgoat.container.lessons.Category;
import org.owasp.webgoat.container.lessons.Lesson;
import org.owasp.webgoat.container.lessons.LessonTags;
import org.owasp.webgoat.container.lessons.Level;
import org.owasp.webgoat.container.lessons.Topic;
import org.springframework.stereotype.Component;

/**
 * Account mix-up: every login, code and token is genuine, but nobody checks whether two identities
 * belong to the same person. The learner meets that in an OAuth connect flow and in a request that
 * carries both a session and a bearer token.
 */
@LessonTags(level = Level.INTERMEDIATE, topics = Topic.AUTHENTICATION)
@Component
public class AccountMixup extends Lesson {

  @Override
  public Category getDefaultCategory() {
    return Category.AUTHENTICATION_FAILURES;
  }

  @Override
  public String getTitle() {
    return "accountmixup.title";
  }
}
