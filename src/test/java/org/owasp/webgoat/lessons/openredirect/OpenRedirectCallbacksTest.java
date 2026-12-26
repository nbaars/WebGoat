/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.openredirect;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class OpenRedirectCallbacksTest {

  private static final String ORIGIN = "http://localhost:8080";
  private static final Set<String> ALLOWED = Set.of("http://localhost:8080");

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/WebGoat/OpenRedirect/oauth/done",
        "http://localhost:8080/WebGoat/OpenRedirect/oauth/done",
        "//127.0.0.1:9090/WebWolf/landing",
        "http://localhost:8080@127.0.0.1:9090/WebWolf/landing",
        "http://localhost:8080.attacker.example/"
      })
  void naivePrefixCheckLetsThroughWhatStartsRight(String callback) {
    assertThat(OpenRedirectCallbacks.naivePrefixCheck(callback, ORIGIN)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {"http://127.0.0.1:9090/WebWolf/landing", "https://localhost:8080/"})
  void naivePrefixCheckRejectsOtherBeginnings(String callback) {
    assertThat(OpenRedirectCallbacks.naivePrefixCheck(callback, ORIGIN)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/WebGoat/OpenRedirect/oauth/done",
        "http://localhost:8080/WebGoat/OpenRedirect/oauth/done",
        "HTTP://LOCALHOST:8080/WebGoat",
      })
  void allowListAcceptsGoatShop(String callback) {
    assertThat(OpenRedirectCallbacks.rejectReason(callback, ALLOWED)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "//127.0.0.1:9090/WebWolf/landing",
        "http://localhost:8080@127.0.0.1:9090/WebWolf/landing",
        "http://localhost:8080.attacker.example/",
        "http://127.0.0.1:9090/WebWolf/landing",
        "https://localhost:8080/",
        "/\\127.0.0.1:9090/WebWolf/landing",
        "javascript:alert(1)",
        "WebGoat/relative",
        ""
      })
  void allowListRejectsEverythingElse(String callback) {
    assertThat(OpenRedirectCallbacks.rejectReason(callback, ALLOWED)).isPresent();
  }

  @ParameterizedTest
  @CsvSource({
    "/done, /done?access_token=T",
    "http://ww/landing?x=1, http://ww/landing?x=1&access_token=T",
    "http://ww/landing#frag, http://ww/landing?access_token=T#frag"
  })
  void tokenGoesInTheQueryString(String callback, String expected) {
    assertThat(OpenRedirectCallbacks.withAccessToken(callback, "T")).isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({
    "/WebGoat/OpenRedirect/oauth/done, false",
    "http://localhost:8080/x, false",
    "http://localhost:80/x, true",
    "//127.0.0.1:9090/WebWolf/landing, true",
    "http://localhost:8080@127.0.0.1:9090/WebWolf/landing, true",
    "http://127.0.0.1:9090/WebWolf/landing, true"
  })
  void leavesOriginFollowsTheBrowser(String callback, boolean leaves) {
    assertThat(OpenRedirectCallbacks.leavesOrigin(callback, "http://localhost:8080/WebGoat/"))
        .isEqualTo(leaves);
  }
}
