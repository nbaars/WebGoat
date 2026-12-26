/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.openredirect;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** The callback handling of GoatShop's login flow (Task 5 and 5b). */
final class OpenRedirectCallbacks {

  private OpenRedirectCallbacks() {}

  /**
   * Task 5b: GoatShop's first "fix". A path on GoatShop is fine, and so is an absolute URL that
   * starts with GoatShop's own origin.
   *
   * <p>Intentionally vulnerable: the check looks at how the string begins, not at the host a
   * browser will go to. {@code //attacker.example/} and {@code http://goatshop@attacker.example/}
   * both pass.
   */
  static boolean naivePrefixCheck(String callback, String goatShopOrigin) {
    return callback.startsWith("/") || callback.startsWith(goatShopOrigin);
  }

  /**
   * The real fix, like {@code allowedCallbackOrigins} of the fixed Grails versions: parse the URL
   * and compare scheme, host and port exactly with an allow-list. A relative path is allowed only if
   * it really is a path.
   *
   * @return empty if the callback is allowed, otherwise why it is rejected
   */
  static Optional<String> rejectReason(String callback, Set<String> allowedOrigins) {
    if (callback == null || callback.isBlank()) {
      return Optional.of("no callback");
    }
    if (callback.contains("\\") || callback.chars().anyMatch(c -> c < 0x20 || c == 0x7f)) {
      return Optional.of("backslash or control character");
    }
    URI uri;
    try {
      uri = new URI(callback);
    } catch (URISyntaxException e) {
      return Optional.of("not a valid URL");
    }
    if (uri.getScheme() == null) {
      if (uri.getRawAuthority() != null || !callback.startsWith("/")) {
        return Optional.of("a URL starting with // goes to another host");
      }
      return Optional.empty();
    }
    if (uri.getRawUserInfo() != null) {
      return Optional.of("URL contains userinfo (the part before @)");
    }
    var origin = origin(uri);
    if (origin.isEmpty()) {
      return Optional.of("no http(s) origin");
    }
    if (!allowedOrigins.contains(origin.get())) {
      return Optional.of("origin " + origin.get() + " is not in allowedCallbackOrigins");
    }
    return Optional.empty();
  }

  /** Canonical {@code scheme://host:port} of an absolute http(s) URL. */
  static Optional<String> origin(URI uri) {
    var scheme = uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT);
    if (!"http".equals(scheme) && !"https".equals(scheme) || uri.getHost() == null) {
      return Optional.empty();
    }
    int port = uri.getPort() != -1 ? uri.getPort() : "https".equals(scheme) ? 443 : 80;
    return Optional.of(scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT) + ":" + port);
  }

  /** Canonical origin of a base URL such as {@code http://localhost:8080/WebGoat}. */
  static String origin(String baseUrl) {
    return origin(URI.create(baseUrl)).orElseThrow();
  }

  /**
   * Whether a browser that follows {@code Location: callback} from {@code goatShopUrl} leaves
   * GoatShop's origin.
   */
  static boolean leavesOrigin(String callback, String goatShopUrl) {
    try {
      var target = URI.create(goatShopUrl).resolve(new URI(callback));
      return origin(target).map(o -> !o.equals(origin(goatShopUrl))).orElse(false);
    } catch (URISyntaxException | IllegalArgumentException e) {
      return false;
    }
  }

  /**
   * Add the access token to the query string of the callback. WebGoat's choice: a fragment would
   * never reach WebWolf's request log (see the Task 5 page). The fragment, if any, stays at the end.
   */
  static String withAccessToken(String callback, String token) {
    int hash = callback.indexOf('#');
    var base = hash >= 0 ? callback.substring(0, hash) : callback;
    var fragment = hash >= 0 ? callback.substring(hash) : "";
    return base + (base.contains("?") ? "&" : "?") + "access_token=" + token + fragment;
  }
}
