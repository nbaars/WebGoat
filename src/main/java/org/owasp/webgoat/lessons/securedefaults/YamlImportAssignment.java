/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;
import static org.springframework.web.util.HtmlUtils.htmlEscape;

import java.util.List;
import java.util.Map;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * Case 2, part A: the config import switched SnakeYAML's tag inspector off to make "Global tag is
 * not allowed" go away. Now the document decides which class is created.
 */
@RestController
@AssignmentHints({
  "securedefaults.yaml.tags.hint1",
  "securedefaults.yaml.tags.hint2",
  "securedefaults.yaml.tags.hint3"
})
public class YamlImportAssignment implements AssignmentEndpoint {

  static final int MAX_DOCUMENT_LENGTH = 8192;

  @PostMapping("/SecureDefaults/yaml/import")
  public AttackResult importConfig(
      @CurrentUsername String username,
      @RequestParam(value = "config", defaultValue = "") String config) {
    if (config.length() > MAX_DOCUMENT_LENGTH) {
      return failed(this).feedback("securedefaults.yaml.too-long").build();
    }
    Canary.Watched<Object> loaded;
    try {
      loaded = Canary.watch(() -> teamsYaml().load(config));
    } catch (YAMLException e) {
      var blocked = blockedClass(e);
      if (blocked != null) {
        return failed(this)
            .feedback("securedefaults.yaml.tags.blocked")
            .feedbackArgs(htmlEscape(blocked))
            .build();
      }
      return failed(this)
          .feedback("securedefaults.yaml.parse-error")
          .output("<pre>" + BlogImportAssignment.htmlLines(e.getMessage()) + "</pre>")
          .build();
    }
    var output = describe(loaded.result());
    if (loaded.canaries().contains(username)) {
      return success(this).feedback("securedefaults.yaml.tags.success").output(output).build();
    }
    if (!loaded.canaries().isEmpty()) {
      return failed(this)
          .feedback("securedefaults.yaml.tags.other-user")
          .feedbackArgs(htmlEscape(String.join(", ", loaded.canaries())))
          .output(output)
          .build();
    }
    return failed(this).feedback("securedefaults.yaml.tags.imported").output(output).build();
  }

  /** The class WebGoat refused, when that is why loading failed; SnakeYAML wraps the exception. */
  private static String blockedClass(Throwable e) {
    for (Throwable cause = e; cause != null; cause = cause.getCause()) {
      if (cause instanceof SharedServerConstructor.BlockedClassException blocked) {
        return blocked.className();
      }
    }
    return null;
  }

  /**
   * What the team wrote. On the page it is {@code new Yaml(new Constructor(Object.class, o))}; here
   * the constructor refuses classes outside a short list, see {@link SharedServerConstructor}.
   */
  static Yaml teamsYaml() {
    LoaderOptions options = new LoaderOptions();
    options.setTagInspector(tag -> true); // "make the error go away"
    return new Yaml(new SharedServerConstructor(options));
  }

  /** The loaded document as the team's import log would show it: type and value per entry. */
  static String describe(Object value) {
    var html = new StringBuilder("<table class=\"table table-sm\"><tbody>");
    if (value instanceof Map<?, ?> map) {
      map.forEach((key, entry) -> html.append(row(String.valueOf(key), entry)));
    } else {
      html.append(row("(document)", value));
    }
    return html.append("</tbody></table>").toString();
  }

  private static String row(String key, Object value) {
    String type =
        value == null
            ? "null"
            : value instanceof List<?>
                ? "list"
                : value instanceof Map<?, ?> ? "map" : value.getClass().getName();
    String text = String.valueOf(value);
    if (text.length() > 200) {
      text = text.substring(0, 200) + "...";
    }
    return "<tr><th>"
        + htmlEscape(key)
        + "</th><td><code>"
        + htmlEscape(type)
        + "</code></td><td>"
        + htmlEscape(text)
        + "</td></tr>";
  }
}
