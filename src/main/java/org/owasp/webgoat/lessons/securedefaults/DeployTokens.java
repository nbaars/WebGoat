/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * One random deploy token per user, written to a file in the WebGoat user directory. The XML
 * assignment is solved when that token comes back through an external entity.
 */
@Component
public class DeployTokens {

  static final String FILE_NAME = "deploy-token.txt";

  private final Path root;
  private final SecureRandom random = new SecureRandom();
  private final Map<String, String> tokens = new ConcurrentHashMap<>();

  public DeployTokens(@Value("${webgoat.user.directory}") String userDirectory) {
    this.root = Path.of(userDirectory, "SecureDefaults");
  }

  /** The token of this user; the file is (re)written when it does not exist yet. */
  public String tokenFor(String username) {
    return tokens.compute(
        username,
        (user, token) -> {
          var file = fileFor(user);
          if (token != null && Files.exists(file)) {
            return token;
          }
          return write(user, "wg-deploy-" + HexFormat.of().formatHex(nextBytes()));
        });
  }

  /** Throws the old token away and writes a new one. */
  public void reset(String username) {
    tokens.compute(
        username, (user, token) -> write(user, "wg-deploy-" + HexFormat.of().formatHex(nextBytes())));
  }

  public Path fileFor(String username) {
    return root.resolve(username).resolve(FILE_NAME);
  }

  private byte[] nextBytes() {
    var bytes = new byte[8];
    random.nextBytes(bytes);
    return bytes;
  }

  private String write(String username, String token) {
    var file = fileFor(username);
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, token, UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return token;
  }
}
