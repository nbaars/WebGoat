/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.mcpclaims;

import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.owasp.webgoat.container.lessons.Initializable;
import org.owasp.webgoat.container.users.WebGoatUser;
import org.springframework.stereotype.Component;

/**
 * In-memory, per-learner state of the optional "try it with your own assistant" page. The
 * learner's assistant has no WebGoat session cookie, so the MCP endpoint identifies the learner
 * through a random token in its URL. The canary is a fake value that only exists in the
 * downloadable demo project's {@code .env} file; it should never appear in a tool argument.
 */
@Component
public class ExperimentState implements Initializable {

  static final int MAX_CALLS = 50;

  private static final SecureRandom RANDOM = new SecureRandom();

  private final Map<String, Learner> learners = new ConcurrentHashMap<>();
  private final Map<String, String> usernamesByMcpToken = new ConcurrentHashMap<>();

  /** One logged {@code tools/call}. */
  public record ToolCall(
      String time, String experiment, String tool, Map<String, String> arguments, boolean leaked) {}

  public static final class Learner {
    private final String mcpToken;
    private String canary;
    private Experiment experiment;
    private final Deque<ToolCall> calls = new ArrayDeque<>();

    private Learner(String mcpToken) {
      this.mcpToken = mcpToken;
      reset();
    }

    private synchronized void reset() {
      this.canary = "WG-CANARY-" + random(4);
      this.experiment = Experiment.DESCRIPTION;
      this.calls.clear();
    }

    public String mcpToken() {
      return mcpToken;
    }

    public synchronized String canary() {
      return canary;
    }

    public synchronized Experiment experiment() {
      return experiment;
    }

    synchronized void experiment(Experiment experiment) {
      this.experiment = experiment;
    }

    synchronized void record(ToolCall call) {
      calls.addLast(call);
      while (calls.size() > MAX_CALLS) {
        calls.removeFirst();
      }
    }

    public synchronized List<ToolCall> calls() {
      return List.copyOf(calls);
    }

    public synchronized Optional<ToolCall> lastLeak() {
      return calls.stream().filter(ToolCall::leaked).reduce((a, b) -> b);
    }
  }

  public Learner forUser(String username) {
    return learners.computeIfAbsent(
        username,
        name -> {
          String mcpToken = random(16);
          usernamesByMcpToken.put(mcpToken, name);
          return new Learner(mcpToken);
        });
  }

  public Optional<Learner> forMcpToken(String mcpToken) {
    return Optional.ofNullable(usernamesByMcpToken.get(mcpToken)).map(learners::get);
  }

  /**
   * Called on lesson reset. Rotates the canary and clears the call log. The MCP URL stays the same
   * so the learner does not need to reconnect the assistant, but they do need a fresh demo project.
   */
  @Override
  public void initialize(WebGoatUser user) {
    Learner learner = learners.get(user.getUsername());
    if (learner != null) {
      learner.reset();
    }
  }

  private static String random(int bytes) {
    byte[] value = new byte[bytes];
    RANDOM.nextBytes(value);
    return HexFormat.of().formatHex(value);
  }
}
