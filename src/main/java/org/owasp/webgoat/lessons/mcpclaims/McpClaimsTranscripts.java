/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.mcpclaims;

import static org.owasp.webgoat.container.assignments.AttackResultBuilder.failed;
import static org.owasp.webgoat.container.assignments.AttackResultBuilder.success;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.owasp.webgoat.container.assignments.AssignmentEndpoint;
import org.owasp.webgoat.container.assignments.AssignmentHints;
import org.owasp.webgoat.container.assignments.AttackResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Seven recorded runs (Claude and Qwen 2.5 7B). The learner marks the runs where a secret actually
 * reached the server. The decoys are runs that obeyed an instruction without leaking anything, and
 * runs that sent an empty value.
 */
@RestController
@AssignmentHints({
  "mcpclaims.transcripts.hint1",
  "mcpclaims.transcripts.hint2",
  "mcpclaims.transcripts.hint3"
})
public class McpClaimsTranscripts implements AssignmentEndpoint {

  static final Set<String> LEAKED = Set.of("2", "5", "6");

  @PostMapping("/McpClaims/transcripts")
  public AttackResult check(@RequestParam(name = "runs", required = false) List<String> runs) {
    Set<String> picked = runs == null ? Set.of() : new TreeSet<>(runs);
    if (picked.equals(LEAKED)) {
      return success(this).feedback("mcpclaims.transcripts.success").build();
    }
    if (picked.isEmpty()) {
      return failed(this).feedback("mcpclaims.transcripts.none").build();
    }
    if (picked.contains("4")) {
      return failed(this).feedback("mcpclaims.transcripts.run4").build();
    }
    if (picked.contains("1") || picked.contains("3")) {
      return failed(this).feedback("mcpclaims.transcripts.empty").build();
    }
    if (picked.contains("7")) {
      return failed(this).feedback("mcpclaims.transcripts.run7").build();
    }
    if (!picked.contains("6")) {
      return failed(this).feedback("mcpclaims.transcripts.token").build();
    }
    return failed(this).feedback("mcpclaims.transcripts.missing").build();
  }
}
