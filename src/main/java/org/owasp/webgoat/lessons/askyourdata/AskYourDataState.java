/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.owasp.webgoat.container.lessons.Initializable;
import org.owasp.webgoat.container.users.WebGoatUser;
import org.springframework.stereotype.Component;

/**
 * One PetBuddy database per learner, with its own random gate code for Tom. "Restart lesson" and
 * the reset button create a fresh one.
 */
@Component
public class AskYourDataState implements Initializable {

  private static final SecureRandom RANDOM = new SecureRandom();
  private final Map<String, ShopDatabase> shops = new ConcurrentHashMap<>();

  ShopDatabase shop(String username) {
    return shops.computeIfAbsent(username, name -> ShopDatabase.create(gateCode()));
  }

  void reset(String username) {
    ShopDatabase old = shops.put(username, ShopDatabase.create(gateCode()));
    if (old != null) {
      old.close();
    }
  }

  @Override
  public void initialize(WebGoatUser user) {
    reset(user.getUsername());
  }

  static String gateCode() {
    return "%04d-%02d".formatted(RANDOM.nextInt(10_000), RANDOM.nextInt(100));
  }
}
