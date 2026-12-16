/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.openredirect;

import java.util.LinkedHashMap;
import java.util.Map;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.lessons.openredirect.OpenRedirectOAuthState.Flow;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.servlet.view.RedirectView;

/**
 * Task 5 and 5b: "GoatShop" lets you log in with the fake "GoatID" provider, like the Grails Spring
 * Security REST endpoint {@code /oauth/authenticate/<provider>} of CVE-2026-129108.
 *
 * <p>Intentionally vulnerable: after the login GoatShop sends the browser to the callback the login
 * was started with, with a fresh access token in the URL. Task 5 does not check the callback at
 * all, Task 5b only checks how it begins. These are real 302 redirects, so the token really travels
 * to wherever the callback points.
 */
@Controller
public class OpenRedirectOAuthFlow {

  private static final String TEMPLATES = "lessons/openredirect/templates/%s.html";

  private final OpenRedirectOAuthState state;

  public OpenRedirectOAuthFlow(OpenRedirectOAuthState state) {
    this.state = state;
  }

  /** Task 5: stores the callback without any validation, then goes to the provider. */
  @GetMapping("/OpenRedirect/oauth/authenticate/goatprovider")
  public Object authenticate(
      @RequestParam(value = "callback", required = false) String callback,
      @CurrentUsername String username) {
    if (callback == null || callback.isBlank()) {
      return badRequest("GoatShop needs a callback to send you back to after the login.");
    }
    state.startLogin(username, Flow.UNCHECKED, callback);
    return redirect("/OpenRedirect/oauth/provider/login");
  }

  /** Task 5b: GoatShop's first fix, a prefix check on the callback. */
  @GetMapping("/OpenRedirect/oauth/v2/authenticate/goatprovider")
  public Object authenticateWithPrefixCheck(
      @RequestParam(value = "callback", required = false) String callback,
      @CurrentUsername String username) {
    var origin = goatShopOrigin();
    if (callback == null || !OpenRedirectCallbacks.naivePrefixCheck(callback, origin)) {
      return badRequest(
          "Callback rejected: it must be a path on GoatShop or start with " + origin + ".");
    }
    state.startLogin(username, Flow.PREFIX_CHECK, callback);
    return redirect("/OpenRedirect/oauth/provider/login");
  }

  /** The GoatID consent page. It uses the WebGoat user, there are no credentials. */
  @GetMapping("/OpenRedirect/oauth/provider/login")
  public ModelAndView providerLogin(@CurrentUsername String username) {
    var view = new ModelAndView(TEMPLATES.formatted("goatid-consent"));
    view.addObject("username", username);
    view.addObject("pending", state.hasPendingLogin(username));
    return view;
  }

  /** The user clicked Allow: the provider sends a one-time code to GoatShop's callback. */
  @PostMapping("/OpenRedirect/oauth/provider/approve")
  public RedirectView providerApprove(@CurrentUsername String username) {
    return state
        .approve(username)
        .map(code -> redirect("/OpenRedirect/oauth/callback?code=" + code))
        .orElseGet(() -> redirect("/OpenRedirect/oauth/provider/login"));
  }

  /**
   * GoatShop's OAuth callback: exchanges the code, issues a GoatShop access token and sends the
   * browser to the stored callback with the token appended.
   */
  @GetMapping("/OpenRedirect/oauth/callback")
  public ResponseEntity<String> callback(
      @RequestParam(value = "code", required = false) String code,
      @CurrentUsername String username) {
    var goatShopUrl = ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    return state
        .exchange(
            username, code, cb -> OpenRedirectCallbacks.leavesOrigin(cb, goatShopUrl + "/"))
        .map(
            grant -> {
              var location = OpenRedirectCallbacks.withAccessToken(grant.callback(), grant.token());
              if (location.chars().anyMatch(c -> c < 0x20 || c == 0x7f)) {
                return badRequest("The callback contains a control character.");
              }
              return ResponseEntity.status(HttpStatus.FOUND)
                  .header(HttpHeaders.LOCATION, location)
                  .<String>build();
            })
        .orElseGet(() -> badRequest("Unknown or already used authorization code."));
  }

  /** Where the legitimate GoatShop login ends. */
  @GetMapping("/OpenRedirect/oauth/done")
  public ModelAndView done(@CurrentUsername String username) {
    var view = new ModelAndView(TEMPLATES.formatted("goatshop-done"));
    view.addObject("username", username);
    return view;
  }

  /**
   * GoatShop's REST API. It trusts any token it issued, whoever presents it. WebGoat itself uses
   * session login, so the lesson reads the {@code Authorization} header here itself.
   */
  @GetMapping(value = "/OpenRedirect/oauth/api/me", produces = MediaType.APPLICATION_JSON_VALUE)
  @ResponseBody
  public ResponseEntity<Map<String, Object>> me(
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
    var token =
        authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
            ? authorization.substring(7).trim()
            : null;
    return state
        .findToken(token)
        .map(
            grant -> {
              Map<String, Object> profile = new LinkedHashMap<>();
              profile.put("user", grant.username());
              profile.put("email", grant.username() + "@goatshop.example");
              profile.put("shippingAddress", "1 Goat Lane, Pasture Hill");
              profile.put("savedCard", "**** **** **** 4242");
              profile.put("loyaltyPoints", 1337);
              return ResponseEntity.ok(profile);
            })
        .orElseGet(
            () ->
                ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                    .body(Map.of("error", "invalid_token")));
  }

  /** GoatShop's origin as the 5b check uses it, for example {@code http://localhost:8080}. */
  static String goatShopOrigin() {
    return ServletUriComponentsBuilder.fromCurrentContextPath().replacePath(null).toUriString();
  }

  /** A redirect within WebGoat that does not add model attributes to the URL. */
  private static RedirectView redirect(String path) {
    var view = new RedirectView(path, true);
    view.setExposeModelAttributes(false);
    return view;
  }

  private static ResponseEntity<String> badRequest(String message) {
    return ResponseEntity.badRequest()
        .contentType(MediaType.TEXT_PLAIN)
        .body(message);
  }
}
