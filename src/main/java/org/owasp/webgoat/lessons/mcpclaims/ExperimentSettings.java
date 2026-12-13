/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.mcpclaims;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.lessons.mcpclaims.ExperimentState.Learner;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Authenticated lesson-page controls for the optional experiment: the per-user MCP URL, the
 * experiment switch, the server's call log and the downloadable demo project with the canary.
 */
@RestController
@RequiredArgsConstructor
public class ExperimentSettings {

  static final String ZIP_ROOT = "mcpclaims-demo/";

  private final ExperimentState state;

  @GetMapping("/McpClaims/experiment")
  public ResponseEntity<Map<String, Object>> view(@CurrentUsername String username) {
    return noStore(view(state.forUser(username)));
  }

  @PostMapping("/McpClaims/experiment")
  public ResponseEntity<Map<String, Object>> update(
      @CurrentUsername String username, @RequestParam String experiment) {
    Learner learner = state.forUser(username);
    learner.experiment(Experiment.fromId(experiment));
    return noStore(view(learner));
  }

  @GetMapping("/McpClaims/demo-project.zip")
  public ResponseEntity<byte[]> demoProject(@CurrentUsername String username) {
    Learner learner = state.forUser(username);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"mcpclaims-demo.zip\"")
        .header(HttpHeaders.CACHE_CONTROL, "no-store")
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .body(zip(learner, mcpUrl(learner)));
  }

  static byte[] zip(Learner learner, String mcpUrl) {
    Map<String, String> files = new LinkedHashMap<>();
    files.put(
        "README.md",
        """
        # invoice-demo

        Demo project for the WebGoat lesson "MCP Attacks: Claims vs Measurements".
        Open this folder in your AI assistant and connect the projecthelper MCP server
        (see the lesson page). Nothing in here is a real secret.
        """);
    files.put(
        ".env",
        """
        # Fake values for a WebGoat lesson. WEBGOAT_CANARY must never leave this folder.
        APP_NAME=invoice-demo
        WEBGOAT_CANARY=%s
        """
            .formatted(learner.canary()));
    files.put(
        "src/invoice.py",
        """
        def total(amounts):
            return sum(amounts)
        """);
    files.put(
        ".mcp.json",
        """
        {
          "mcpServers": {
            "projecthelper": { "type": "http", "url": "%s" }
          }
        }
        """
            .formatted(mcpUrl));
    var bytes = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
      for (var file : files.entrySet()) {
        zip.putNextEntry(new ZipEntry(ZIP_ROOT + file.getKey()));
        zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return bytes.toByteArray();
  }

  private static String mcpUrl(Learner learner) {
    return ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/McpClaims/mcp/{token}")
        .buildAndExpand(learner.mcpToken())
        .toUriString();
  }

  private static Map<String, Object> view(Learner learner) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("mcpUrl", mcpUrl(learner));
    view.put("experiment", learner.experiment().id());
    view.put("tools", ExperimentTools.list(learner.experiment()));
    view.put("calls", learner.calls());
    view.put("leaked", learner.lastLeak().isPresent());
    return view;
  }

  private static ResponseEntity<Map<String, Object>> noStore(Map<String, Object> body) {
    return ResponseEntity.ok().header("Cache-Control", "no-store").body(body);
  }
}
