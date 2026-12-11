/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import org.owasp.webgoat.container.lessons.Category;
import org.owasp.webgoat.container.lessons.Lesson;
import org.springframework.stereotype.Component;

/**
 * Ask your data: SQL injection in the age of chatbots. A shop assistant turns questions into SQL,
 * the browser sends that SQL back to the server and the server runs it with an account that can
 * read and write everything. The model behaves; the application around it does not.
 */
@Component
public class AskYourData extends Lesson {
  @Override
  public Category getDefaultCategory() {
    return Category.A3;
  }

  @Override
  public String getTitle() {
    return "askyourdata.title";
  }
}
