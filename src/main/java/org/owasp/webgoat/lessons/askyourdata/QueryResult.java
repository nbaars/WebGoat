/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.askyourdata;

import java.util.List;
import org.springframework.web.util.HtmlUtils;

/** What one run of SQL returned: rows of the last statement, or rows changed, or an error. */
record QueryResult(List<String> columns, List<List<String>> rows, int updateCount, String error) {

  static QueryResult error(String message) {
    return new QueryResult(List.of(), List.of(), -1, message);
  }

  boolean failed() {
    return error != null;
  }

  boolean contains(String text) {
    return rows.stream().flatMap(List::stream).anyMatch(v -> v != null && v.contains(text));
  }

  /** The result as an HTML table for the lesson page. Every value is escaped. */
  String toHtml() {
    if (failed()) {
      return "<p class='ayd-error'>" + HtmlUtils.htmlEscape(error) + "</p>";
    }
    if (columns.isEmpty()) {
      return "<p class='ayd-changed'>" + updateCount + " row(s) changed.</p>";
    }
    var html = new StringBuilder("<table class='table table-sm table-striped ayd-result'><tr>");
    columns.forEach(c -> html.append("<th>").append(HtmlUtils.htmlEscape(c)).append("</th>"));
    html.append("</tr>");
    for (List<String> row : rows) {
      html.append("<tr>");
      row.forEach(
          v ->
              html.append("<td>")
                  .append(v == null ? "<em>null</em>" : HtmlUtils.htmlEscape(v))
                  .append("</td>"));
      html.append("</tr>");
    }
    if (rows.isEmpty()) {
      html.append("<tr><td colspan='")
          .append(columns.size())
          .append("'><em>no rows</em></td></tr>");
    }
    return html.append("</table>").toString();
  }
}
