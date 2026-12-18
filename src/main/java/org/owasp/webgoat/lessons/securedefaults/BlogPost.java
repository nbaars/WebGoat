/*
 * SPDX-FileCopyrightText: Copyright © 2026 WebGoat authors
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package org.owasp.webgoat.lessons.securedefaults;

/** A blog post as the import endpoint reads it from XML. */
public record BlogPost(String title, String publishDate, String contents, String author) {}
