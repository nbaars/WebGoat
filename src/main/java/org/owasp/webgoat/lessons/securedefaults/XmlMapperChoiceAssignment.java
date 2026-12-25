/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static java.util.stream.Collectors.toCollection;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.xml.stream.XMLInputFactory;
import lombok.RequiredArgsConstructor;
import org.owasp.webgoat.container.CurrentUsername;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.util.xml.StaxUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.dataformat.xml.XmlFactory;
import tools.jackson.dataformat.xml.XmlMapper;

/**
 * Case 1, the choice: which definitions keep the secure default? WebGoat runs the attack of the import assignment
 * against the mappers the learner picks, so the result comes from Jackson and not from a list.
 */
@RestController
@RequiredArgsConstructor
@AssignmentHints({
  "securedefaults.mappers.hint1",
  "securedefaults.mappers.hint2",
  "securedefaults.mappers.hint3"
})
public class XmlMapperChoiceAssignment implements AssignmentEndpoint {

  /** The definitions on the page, with the same code. */
  enum Definition {
    NO_ARGS("A", XmlMapper::new),
    OWN_FACTORY("B", () -> new XmlMapper(new XmlFactory(XMLInputFactory.newInstance()))),
    MAPPER_BUILDER("C", () -> XmlMapper.builder().defaultUseWrapper(false).build()),
    FACTORY_BUILDER(
        "D",
        () ->
            new XmlMapper(
                XmlFactory.builder().xmlInputFactory(XMLInputFactory.newInstance()).build())),
    DEFENSIVE_FACTORY(
        "E", () -> new XmlMapper(new XmlFactory(StaxUtils.createDefensiveInputFactory())));

    private final String label;
    private final Supplier<XmlMapper> mapper;

    Definition(String label, Supplier<XmlMapper> mapper) {
      this.label = label;
      this.mapper = mapper;
    }
  }

  record Outcome(Definition definition, boolean leaked, String result) {}

  private final DeployTokens tokens;

  @PostMapping("/SecureDefaults/xml/mappers")
  public AttackResult choose(
      @RequestParam(defaultValue = "") List<String> mappers, @CurrentUsername String username) {
    var chosen =
        Stream.of(Definition.values())
            .filter(definition -> mappers.contains(definition.name()))
            .collect(toCollection(() -> EnumSet.noneOf(Definition.class)));
    if (chosen.isEmpty()) {
      return failed(this).feedback("securedefaults.mappers.none").build();
    }
    var outcomes = chosen.stream().map(definition -> attack(definition, username)).toList();
    var output = render(outcomes);
    if (outcomes.stream().anyMatch(Outcome::leaked)) {
      return failed(this).feedback("securedefaults.mappers.leaked").output(output).build();
    }
    if (!chosen.equals(safeDefinitions(username))) {
      return failed(this).feedback("securedefaults.mappers.missed").output(output).build();
    }
    return success(this).feedback("securedefaults.mappers.success").output(output).build();
  }

  Set<Definition> safeDefinitions(String username) {
    return Stream.of(Definition.values())
        .filter(definition -> !attack(definition, username).leaked())
        .collect(toCollection(() -> EnumSet.noneOf(Definition.class)));
  }

  /** The document is fixed, so these mappers need no {@link LearnerFilesOnly}. */
  private Outcome attack(Definition definition, String username) {
    var token = tokens.tokenFor(username);
    var xml =
        """
        <!DOCTYPE blogPost [<!ENTITY token SYSTEM "%s">]>
        <blogPost><title>probe</title><contents>&token;</contents></blogPost>
        """
            .formatted(tokens.fileFor(username).toUri());
    try {
      var contents = definition.mapper.get().readValue(xml, BlogPost.class).contents();
      return new Outcome(
          definition, contents != null && contents.contains(token), "contents = " + contents);
    } catch (JacksonException e) {
      return new Outcome(definition, false, e.getOriginalMessage());
    }
  }

  private static String render(List<Outcome> outcomes) {
    var html =
        new StringBuilder(
            "<table class=\"table table-sm sd-results\"><thead><tr><th>Definition</th>"
                + "<th>Attack</th><th>What Jackson did</th></tr></thead><tbody>");
    for (var outcome : outcomes) {
      html.append("<tr class=\"")
          .append(outcome.leaked() ? "sd-wrong" : "sd-ok")
          .append("\"><td>")
          .append(outcome.definition().label)
          .append("</td><td>")
          .append(outcome.leaked() ? "file leaked" : "blocked")
          .append("</td><td><code>")
          .append(BlogImportAssignment.htmlLines(outcome.result()))
          .append("</code></td></tr>");
    }
    return html.append("</tbody></table>").toString();
  }
}
