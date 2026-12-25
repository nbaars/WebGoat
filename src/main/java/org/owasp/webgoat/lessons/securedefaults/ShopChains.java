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
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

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
    AUTHENTICATED("authenticated()"),
    ADMIN_ONLY("hasRole(\"ADMIN\")");

    private final String code;

    Rule(String code) {
      this.code = code;
    }

    String code() {
      return code;
    }
  }

  /** Who sends a request to the shop. */
  enum Caller {
    VISITOR,
    CUSTOMER,
    ADMIN
  }

  /** One {@code @Bean SecurityFilterChain} of the team, in declaration order. */
  record Chain(String bean, String pattern, Rule rule, Integer order, DefaultSecurityFilterChain chain) {

    Chain(String bean, String pattern, Rule rule, Integer order) {
      this(bean, pattern, rule, order, new DefaultSecurityFilterChain(matcher(pattern)));
    }

    private static RequestMatcher matcher(String pattern) {
      return pattern == null
          ? AnyRequestMatcher.INSTANCE
          : PathPatternRequestMatcher.pathPattern(pattern);
    }

    boolean matchesAnyRequest() {
      return pattern == null;
    }

    int status(Caller caller) {
      return switch (rule) {
        case PERMIT_ALL -> 200;
        case AUTHENTICATED -> caller == Caller.VISITOR ? 401 : 200;
        case ADMIN_ONLY ->
            switch (caller) {
              case VISITOR -> 401;
              case CUSTOMER -> 403;
              case ADMIN -> 200;
            };
      };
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
  static final String EVERYTHING_ELSE = "everythingElse";

  private final List<Chain> chains;

  private ShopChains(List<Chain> chains) {
    this.chains = chains;
  }

  /** The chains as the team declared them, with the given {@code @Order} values. */
  static ShopChains withOrders(Integer publicApiOrder, Integer adminApiOrder) {
    return sorted(teamsChains(publicApiOrder, adminApiOrder));
  }

  /** The chains of the team, and after them a chain that has no {@code securityMatcher}. */
  static ShopChains withCatchAll(
      Integer publicApiOrder, Integer adminApiOrder, Integer everythingElseOrder) {
    var declared = teamsChains(publicApiOrder, adminApiOrder);
    declared.add(new Chain(EVERYTHING_ELSE, null, Rule.AUTHENTICATED, everythingElseOrder));
    return sorted(declared);
  }

  private static List<Chain> teamsChains(Integer publicApiOrder, Integer adminApiOrder) {
    var declared = new ArrayList<Chain>();
    declared.add(new Chain(PUBLIC_API, "/api/**", Rule.PERMIT_ALL, publicApiOrder));
    declared.add(new Chain(ADMIN_API, "/api/admin/**", Rule.ADMIN_ONLY, adminApiOrder));
    return declared;
  }

  private static ShopChains sorted(List<Chain> declared) {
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

  /**
   * False when a chain for any request is not the last one. Spring Security's own {@code
   * WebSecurityFilterChainValidator} then refuses to start the application.
   */
  boolean startsUp() {
    return chains.stream().limit(chains.size() - 1L).noneMatch(Chain::matchesAnyRequest);
  }

  /** Runs a GET for {@code path} through the chains. */
  Decision handle(HttpServletRequest base, String path, Caller caller) {
    var request = new SimulatedRequest(base, path);
    for (var chain : chains) {
      if (chain.chain().matches(request)) {
        return new Decision(Optional.of(chain), chain.status(caller));
      }
    }
    // No chain matched: Spring Security does not look at this request at all.
    return new Decision(Optional.empty(), 200);
  }
}
