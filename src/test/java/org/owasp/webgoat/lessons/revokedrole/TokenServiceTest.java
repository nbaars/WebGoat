/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.revokedrole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.owasp.webgoat.lessons.revokedrole.ContractTestAssignment.Assertion;
import org.owasp.webgoat.lessons.revokedrole.ContractTestAssignment.Build;
import org.owasp.webgoat.lessons.revokedrole.ContractTestAssignment.ContractTest;
import org.owasp.webgoat.lessons.revokedrole.ContractTestAssignment.Control;
import org.owasp.webgoat.lessons.revokedrole.ContractTestAssignment.FirstLogin;
import org.owasp.webgoat.lessons.revokedrole.ContractTestAssignment.Routes;
import org.owasp.webgoat.lessons.revokedrole.TokenService.RejectedException;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.LoginRoles;
import org.owasp.webgoat.lessons.revokedrole.TokenServiceConfig.RefreshRoles;

class TokenServiceTest {

  private static final String SAM = UserDirectory.SAM;
  private static final String ROLE = UserDirectory.REFUND_APPROVER;

  private final TokenService copyingService =
      new TokenService(TokenServiceConfig.of(RefreshRoles.COPY_TOKEN, LoginRoles.DIRECTORY));

  @Test
  void copyingRefreshKeepsARevokedRoleLongAfterEveryOldTokenExpired() throws Exception {
    var tokens = copyingService.login(SAM);
    copyingService.revokeRole(SAM, ROLE);

    for (int i = 0; i < 500; i++) {
      copyingService.advance(Duration.ofMinutes(5));
      tokens = copyingService.refresh(tokens.accessToken(), tokens.refreshToken());
    }

    assertThat(copyingService.directory().rolesOf(SAM)).containsExactly(UserDirectory.CLERK);
    assertThat(copyingService.approveRefund(tokens.accessToken())).isNotNull();
  }

  @Test
  void refreshTokenWorksOnceAndOnlyForItsOwnSession() throws Exception {
    var sam = copyingService.login(SAM);
    var olga = copyingService.login(UserDirectory.OLGA);
    copyingService.refresh(sam.accessToken(), sam.refreshToken());

    assertThatThrownBy(() -> copyingService.refresh(sam.accessToken(), sam.refreshToken()))
        .isInstanceOf(RejectedException.class);
    assertThatThrownBy(() -> copyingService.refresh(sam.accessToken(), olga.refreshToken()))
        .isInstanceOf(RejectedException.class);
  }

  @Test
  void tokensOfAnotherServiceAreRejected() {
    var other = new TokenService(TokenServiceConfig.safe()).login(SAM);

    assertThatThrownBy(() -> copyingService.approveRefund(other.accessToken()))
        .isInstanceOf(RejectedException.class)
        .hasMessageContaining("signature");
  }

  static Stream<TokenServiceConfig> fixes() {
    var configs = new ArrayList<TokenServiceConfig>();
    for (var refresh : RefreshRoles.values()) {
      for (var login : LoginRoles.values()) {
        for (int lifetime : new int[] {5, TokenServiceFixAssignment.LONG_LIFETIME}) {
          configs.add(TokenServiceConfig.of(refresh, login).withLifetimeMinutes(lifetime));
        }
      }
    }
    return configs.stream();
  }

  @ParameterizedTest
  @MethodSource("fixes")
  void onlyTheSafeSettingsPassEveryCheck(TokenServiceConfig config) {
    var passes =
        TokenServiceFixAssignment.run(config).stream().allMatch(TokenServiceFixAssignment.Check::ok);

    assertThat(passes).isEqualTo(config.equals(TokenServiceConfig.safe()));
  }

  @Test
  void endingSessionsWhenAnAdminRevokesARoleMissesTina() {
    var config =
        TokenServiceConfig.of(RefreshRoles.COPY_TOKEN_END_SESSION_ON_REVOKE, LoginRoles.DIRECTORY);

    assertThat(TokenServiceFixAssignment.run(config))
        .filteredOn(check -> !check.ok())
        .extracting(TokenServiceFixAssignment.Check::name)
        .containsExactly("Tina leaves her team, then she refreshes");
  }

  static Stream<ContractTest> contractTests() {
    var tests = new ArrayList<ContractTest>();
    for (var firstLogin : FirstLogin.values()) {
      for (var routes : Routes.values()) {
        for (var assertion : Assertion.values()) {
          for (var control : Control.values()) {
            tests.add(new ContractTest(firstLogin, routes, assertion, control));
          }
        }
      }
    }
    return tests.stream();
  }

  @ParameterizedTest
  @MethodSource("contractTests")
  void onlyTheCompleteContractTestFindsEveryBrokenBuild(ContractTest test) {
    var complete =
        new ContractTest(FirstLogin.BEFORE, Routes.BOTH, Assertion.BOTH, Control.OLGA);
    var results = ContractTestAssignment.runAgainstAllBuilds(test);

    assertThat(results.get(Build.SAFE)).as("green on the correct build").isTrue();
    assertThat(ContractTestAssignment.asExpected(results)).isEqualTo(test.equals(complete));
  }
}
