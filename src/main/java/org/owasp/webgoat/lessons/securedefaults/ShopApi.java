/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** The responses of the shop team's API, behind {@link ShopChains}. */
final class ShopApi {

  static final String ADMIN_USERS = "/api/admin/users";
  static final String ACCOUNT_ORDERS = "/account/orders";
  static final int MAX_PATH_LENGTH = 100;
  private static final Pattern PATH = Pattern.compile("/[A-Za-z0-9/_.\\-]*");

  private static final Map<String, String> RESPONSES =
      Map.of(
          "/api/products",
          """
          [{"id":1,"name":"Goat cheese","price":4.50},{"id":2,"name":"Hay bale","price":12.00}]""",
          "/api/orders",
          """
          [{"id":"o-1041","items":2,"status":"SHIPPED"}]""",
          ACCOUNT_ORDERS,
          """
          [{"id":"o-1041","customer":"linus","address":"1 Goat Lane"}]""",
          ADMIN_USERS,
          """
          [{"username":"ada","role":"ADMIN","email":"ada@shop.example.invalid"},\
          {"username":"grace","role":"SUPPORT","email":"grace@shop.example.invalid"},\
          {"username":"linus","role":"USER","email":"linus@shop.example.invalid"}]""");

  private ShopApi() {}

  /** The path without a trailing slash, or empty when it is not a path the console sends. */
  static Optional<String> normalize(String path) {
    if (path == null || path.length() > MAX_PATH_LENGTH || !PATH.matcher(path).matches()) {
      return Optional.empty();
    }
    var normalized = path;
    while (normalized.length() > 1 && normalized.endsWith("/")) {
      normalized = normalized.substring(0, normalized.length() - 1);
    }
    return Optional.of(normalized);
  }

  static Optional<String> body(String path) {
    return Optional.ofNullable(RESPONSES.get(path));
  }
}
