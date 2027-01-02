/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;
import static org.springframework.web.util.HtmlUtils.htmlEscape;

import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Case 2, part B: the config preview raised SnakeYAML's alias limit because a big config was
 * rejected, and returns the loaded document as JSON. Loading an alias bomb is cheap, using it is
 * not.
 *
 * <p>The full expansion never runs here: before the document is written as JSON, a walk that stops
 * at {@link #NODE_CAP} counts its nodes. A document that reaches the cap solves the assignment.
 */
@RestController
@AssignmentHints({
  "securedefaults.yaml.aliases.hint1",
  "securedefaults.yaml.aliases.hint2",
  "securedefaults.yaml.aliases.hint3"
})
public class YamlPreviewAssignment implements AssignmentEndpoint {

  static final int MAX_DOCUMENT_LENGTH = 8192;
  static final long NODE_CAP = 1_000_000;
  static final long PREVIEW_LIMIT = 5_000;

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @PostMapping("/SecureDefaults/yaml/preview")
  public AttackResult preview(@RequestParam(value = "config", defaultValue = "") String config) {
    if (config.length() > MAX_DOCUMENT_LENGTH) {
      return failed(this).feedback("securedefaults.yaml.too-long").build();
    }
    Object document;
    try {
      document = teamsYaml().load(config);
    } catch (YAMLException e) {
      return failed(this)
          .feedback("securedefaults.yaml.parse-error")
          .output("<pre>" + BlogImportAssignment.htmlLines(e.getMessage()) + "</pre>")
          .build();
    }
    var expansion = Expansion.count(document, NODE_CAP);
    var defaults = withDefaults(config);
    if (expansion.capped()) {
      return success(this)
          .feedback("securedefaults.yaml.aliases.success")
          .feedbackArgs(config.length(), NODE_CAP)
          .output(defaults)
          .build();
    }
    if (expansion.nodes() > PREVIEW_LIMIT) {
      return failed(this)
          .feedback("securedefaults.yaml.aliases.grows")
          .feedbackArgs(config.length(), expansion.nodes(), NODE_CAP)
          .output(defaults)
          .build();
    }
    return failed(this)
        .feedback("securedefaults.yaml.aliases.preview")
        .feedbackArgs(expansion.nodes())
        .output("<pre>" + htmlEscape(JSON.writeValueAsString(document)) + "</pre>")
        .build();
  }

  /** What the team wrote: the alias limit raised, otherwise SnakeYAML's safe constructor. */
  static Yaml teamsYaml() {
    LoaderOptions options = new LoaderOptions();
    options.setMaxAliasesForCollections(Integer.MAX_VALUE); // "big configs failed to load"
    return new Yaml(new SafeConstructor(options));
  }

  /** Whether SnakeYAML's default options would have loaded this document. */
  static String withDefaults(String config) {
    try {
      new Yaml(new SafeConstructor(new LoaderOptions())).load(config);
      return "<p>With the default <code>LoaderOptions</code> this document loads as well.</p>";
    } catch (YAMLException e) {
      return "<p>With the default <code>LoaderOptions</code> SnakeYAML rejects it: <code>"
          + htmlEscape(BlogImportAssignment.firstLine(e.getMessage()))
          + "</code></p>";
    }
  }
}
