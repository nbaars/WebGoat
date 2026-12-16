/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.core.Ordered;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * The shop team's two filter chains, built in the lesson instead of as beans: a {@code
 * SecurityFilterChain} bean would change the security of WebGoat itself.
 *
 * <p>Like {@code FilterChainProxy}, the first chain whose matcher matches the request handles it.
 * The chains are sorted by their {@code @Order} the way Spring sorts beans: no {@code @Order} is
 * {@link Ordered#LOWEST_PRECEDENCE}, and equal values keep the order in which the beans are
 * declared.
 */
final class ShopChains {

  /** What a chain's {@code authorizeHttpRequests} allows. */
  enum Rule {
    PERMIT_ALL("permitAll()"),
    ADMIN_ONLY("hasRole(\"ADMIN\")");

    private final String code;

    Rule(String code) {
      this.code = code;
    }

    String code() {
      return code;
    }
  }

  /** One {@code @Bean SecurityFilterChain} of the team, in declaration order. */
  record Chain(String bean, String pattern, Rule rule, Integer order, DefaultSecurityFilterChain chain) {

    Chain(String bean, String pattern, Rule rule, Integer order) {
      this(bean, pattern, rule, order, new DefaultSecurityFilterChain(PathPatternRequestMatcher.pathPattern(pattern)));
    }

    int effectiveOrder() {
      return order == null ? Ordered.LOWEST_PRECEDENCE : order;
    }

    String annotation() {
      return order == null ? "(no @Order)" : "@Order(" + order + ")";
    }
  }

  /** The result of one request: the chain that handled it, if any, and the HTTP status. */
  record Decision(Optional<Chain> chain, int status) {}

  static final String PUBLIC_API = "publicApi";
  static final String ADMIN_API = "adminApi";

  private final List<Chain> chains;

  private ShopChains(List<Chain> chains) {
    this.chains = chains;
  }

  /** The chains as the team declared them, with the given {@code @Order} values. */
  static ShopChains withOrders(Integer publicApiOrder, Integer adminApiOrder) {
    var declared =
        List.of(
            new Chain(PUBLIC_API, "/api/**", Rule.PERMIT_ALL, publicApiOrder),
            new Chain(ADMIN_API, "/api/admin/**", Rule.ADMIN_ONLY, adminApiOrder));
    var sorted = new ArrayList<>(declared);
    sorted.sort(Comparator.comparingInt(Chain::effectiveOrder)); // stable, like Spring
    return new ShopChains(List.copyOf(sorted));
  }

  /** The team's configuration as it is in production. */
  static ShopChains production() {
    return withOrders(1, 2);
  }

  List<Chain> chains() {
    return chains;
  }

  /** Runs a GET for {@code path} through the chains, for a caller with or without ADMIN. */
  Decision handle(HttpServletRequest base, String path, boolean admin) {
    var request = new SimulatedRequest(base, path);
    for (var chain : chains) {
      if (chain.chain().matches(request)) {
        boolean allowed = chain.rule() == Rule.PERMIT_ALL || admin;
        return new Decision(Optional.of(chain), allowed ? 200 : 403);
      }
    }
    // No chain matched: Spring Security does not look at this request at all.
    return new Decision(Optional.empty(), 200);
  }
}
