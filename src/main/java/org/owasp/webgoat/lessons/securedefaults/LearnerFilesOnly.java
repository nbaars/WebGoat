/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.stream.XMLResolver;
import javax.xml.stream.XMLStreamException;
import lombok.RequiredArgsConstructor;

/**
 * Limits the damage of the intentional XXE. WebGoat can be a shared server, so an external entity
 * reaches the files in the learner's own directory and http(s) URLs, such as WebWolf, but not the
 * rest of the disk. This is not a fix: the parser still resolves external entities.
 */
@RequiredArgsConstructor
class LearnerFilesOnly implements XMLResolver {

  private final Path directory;

  @Override
  public Object resolveEntity(String publicId, String systemId, String baseUri, String namespace)
      throws XMLStreamException {
    if (systemId != null && systemId.matches("(?i)https?://.*")) {
      return null; // the parser fetches it, as it does without a resolver
    }
    try {
      var file = Path.of(URI.create(String.valueOf(systemId))).toRealPath();
      if (file.startsWith(directory.toRealPath()) && Files.isRegularFile(file)) {
        // Open the file here, so the parser cannot read the URI in another way than this check.
        return Files.newInputStream(file);
      }
    } catch (IllegalArgumentException
        | java.nio.file.FileSystemNotFoundException
        | IOException
        | SecurityException e) {
      throw new XMLStreamException("Cannot read " + systemId);
    }
    throw new XMLStreamException(
        "WebGoat only lets this lesson read files in your own lesson directory, not " + systemId);
  }
}
