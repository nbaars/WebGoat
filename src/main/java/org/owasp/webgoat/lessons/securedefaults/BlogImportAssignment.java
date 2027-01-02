/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;
import static org.springframework.http.MediaType.ALL_VALUE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;
import static org.springframework.web.util.HtmlUtils.htmlEscape;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import javax.xml.stream.XMLInputFactory;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.owasp.webgoat.container.lessons.Initializable;
import org.owasp.webgoat.container.users.WebGoatUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.dataformat.xml.XmlFactory;
import tools.jackson.dataformat.xml.XmlMapper;

/**
 * Case 1: the blog import reads XML with an {@link XmlMapper} built on {@code
 * XMLInputFactory.newInstance()}. Jackson only hardens an input factory it creates itself, so this
 * one keeps DTDs and external entities switched on.
 */
@RestController
@AssignmentHints({
  "securedefaults.xml.hint1",
  "securedefaults.xml.hint2",
  "securedefaults.xml.hint3",
  "securedefaults.xml.hint4"
})
public class BlogImportAssignment implements AssignmentEndpoint, Initializable {

  static final int MAX_DOCUMENT_LENGTH = 8192;

  // The team's configuration, kept private to this assignment: a bean would replace the XML
  // support of WebGoat itself. "XMLInputFactory.newInstance()" is the vulnerability of the lesson.
  // The resolver is not a fix: it only keeps the learner out of the other files on a shared server.
  private XmlMapper teamsMapper(String username) {
    var inputFactory = XMLInputFactory.newInstance();
    inputFactory.setXMLResolver(new LearnerFilesOnly(tokens.fileFor(username).getParent()));
    return new XmlMapper(new XmlFactory(inputFactory));
  }

  private final DeployTokens tokens;

  public BlogImportAssignment(DeployTokens tokens) {
    this.tokens = tokens;
  }

  /** Where the deploy token of this user is, as a file URL, so the page can show it. */
  @GetMapping(path = "/SecureDefaults/xml/token-location", produces = APPLICATION_JSON_VALUE)
  public Map<String, String> tokenLocation(@CurrentUsername String username) {
    tokens.tokenFor(username);
    return Map.of("url", tokens.fileFor(username).toUri().toString());
  }

  @PostMapping(
      path = "/SecureDefaults/xml/import",
      consumes = ALL_VALUE,
      produces = APPLICATION_JSON_VALUE)
  public AttackResult importPost(@CurrentUsername String username, @RequestBody String xml) {
    if (xml.length() > MAX_DOCUMENT_LENGTH) {
      return failed(this).feedback("securedefaults.xml.too-long").build();
    }
    var token = tokens.tokenFor(username);
    BlogPost post;
    try {
      post = teamsMapper(username).readValue(xml, BlogPost.class);
    } catch (JacksonException e) {
      return failed(this)
          .feedback("securedefaults.xml.parse-error")
          .output(htmlLines(e.getOriginalMessage()))
          .build();
    }
    var preview = preview(post);
    boolean leaked =
        Stream.of(post.title(), post.publishDate(), post.contents(), post.author())
            .filter(Objects::nonNull)
            .anyMatch(value -> value.contains(token));
    if (leaked) {
      return success(this).feedback("securedefaults.xml.success").output(preview).build();
    }
    return failed(this).feedback("securedefaults.xml.imported").output(preview).build();
  }

  private static String preview(BlogPost post) {
    return "<table class=\"table table-sm\"><tbody>"
        + row("title", post.title())
        + row("publishDate", post.publishDate())
        + row("contents", post.contents())
        + row("author", post.author())
        + "</tbody></table>";
  }

  private static String row(String name, String value) {
    return "<tr><th>"
        + name
        + "</th><td><code>"
        + htmlEscape(String.valueOf(value))
        + "</code></td></tr>";
  }

  /** Text of more than one line as HTML. The page shows a line break in the output as an "n". */
  static String htmlLines(String text) {
    return htmlEscape(String.valueOf(text)).replaceAll("\\R", "<br>");
  }

  static String firstLine(String message) {
    return message == null ? "" : message.lines().findFirst().orElse("");
  }

  @Override
  public void initialize(WebGoatUser user) {
    tokens.reset(user.getUsername());
  }
}
