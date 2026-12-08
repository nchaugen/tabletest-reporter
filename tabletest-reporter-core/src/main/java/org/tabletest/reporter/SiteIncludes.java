/*
 * Copyright 2025-present Nils Christian Haugen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.tabletest.reporter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The HTML a hosting site has the reporter insert, as written, at three places of every HTML page:
 * the end of the head, the start of the body and the end of the body. Each comes from a file the
 * {@code site:} section of the sidecar names, read once per report.
 *
 * <p>One file serves every page, so it can ask for three values the reporter fills in for each
 * page: {@code $root}, the relative path from the page up to the report root, {@code $path}, the
 * page's own path without its extension, and {@code $id}, the page's ID ({@link PageIdentity}).
 * {@code $$} writes one dollar sign. The values are escaped
 * for HTML, so a token may stand in an attribute.
 *
 * @param head the HTML for the end of the head, or null for none
 * @param header the HTML for the start of the body, or null for none
 * @param footer the HTML for the end of the body, or null for none
 */
public record SiteIncludes(String head, String header, String footer) {

    /** The absent case: no file is named, and the pages hold the reporter's HTML alone. */
    public static final SiteIncludes NONE = new SiteIncludes(null, null, null);

    private static final Logger LOGGER = System.getLogger(SiteIncludes.class.getName());

    private static final Pattern TOKEN = Pattern.compile("\\$\\$|\\$root\\b|\\$path\\b|\\$id\\b");

    /**
     * Reads the files a {@code site:} section names. A name resolves against the given directory,
     * which is the directory of the sidecar file. A file that is named but not found leaves its
     * place empty, with a warning, so a missing file never fails a report.
     *
     * @param site the raw {@code site:} section
     * @param baseDirectory the directory the file names resolve against
     */
    static SiteIncludes parse(Map<?, ?> site, Path baseDirectory) {
        return new SiteIncludes(
                read(site, "head", baseDirectory),
                read(site, "header", baseDirectory),
                read(site, "footer", baseDirectory));
    }

    /**
     * The template context entries for one page, with the tokens filled in.
     *
     * @param assetRoot the relative path from the page up to the report root
     * @param page what the page is and where it sits
     */
    Map<String, Object> toMap(String assetRoot, PageIdentity page) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("head", filled(head, assetRoot, page));
        context.put("header", filled(header, assetRoot, page));
        context.put("footer", filled(footer, assetRoot, page));
        return context;
    }

    private static String filled(String html, String assetRoot, PageIdentity page) {
        if (html == null) {
            return null;
        }
        return TOKEN.matcher(html)
                .replaceAll(token -> Matcher.quoteReplacement(
                        switch (token.group()) {
                            case "$$" -> "$";
                            case "$root" -> escaped(assetRoot);
                            case "$path" -> escaped(page.path());
                            default -> escaped(page.id() == null ? "" : page.id());
                        }));
    }

    private static String escaped(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    /** The files a {@code site:} section names, resolved against the given directory. */
    static List<Path> filesNamed(Map<?, ?> site, Path baseDirectory) {
        return Stream.of("head", "header", "footer")
                .map(place -> SpecMetadata.stringValue(site, place))
                .filter(Objects::nonNull)
                .map(baseDirectory::resolve)
                .toList();
    }

    private static String read(Map<?, ?> site, String place, Path baseDirectory) {
        String name = SpecMetadata.stringValue(site, place);
        if (name == null) {
            return null;
        }
        Path file = baseDirectory.resolve(name);
        if (!Files.isRegularFile(file)) {
            LOGGER.log(
                    Level.WARNING,
                    "The site section names ''{0}'' for its {1}, but no such file exists; the pages leave it out.",
                    file,
                    place);
            return null;
        }
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
