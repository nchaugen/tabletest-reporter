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

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The list of every page of one report, for a build-time tool that joins the report to its own
 * site: each page's kind, ID, path, file, title and status, and in HTML the version of the look
 * token set the report wrote beside the pages. The reporter writes it as
 * {@value #FILE_NAME} at the report root, in every format. A single-file report writes none: it
 * is one file by promise, and a site that links pages uses the default mode.
 *
 * <p>A script on a report page does not need it: the page carries its own identity on its
 * {@code <html>} element.
 */
final class PagesManifest {

    static final String FILE_NAME = "tabletest-pages.json";

    private static final Logger LOGGER = System.getLogger(PagesManifest.class.getName());

    private static final int VERSION = 1;

    private final List<Map<String, Object>> pages;

    /** The version of the look token set the report wrote beside the pages, or null where it wrote none. */
    private final Integer tokenSet;

    /** The page What changed, or null where the report compares nothing. */
    private final Map<String, Object> changes;

    private PagesManifest(List<Map<String, Object>> pages, Integer tokenSet, Map<String, Object> changes) {
        this.pages = pages;
        this.tokenSet = tokenSet;
        this.changes = changes;
    }

    /** The manifest of a report in the given format, with the address that the layout gives each page. */
    static PagesManifest ofPages(ReportNode root, Format format, PageLayout layout) {
        List<Map<String, Object>> pages = new ArrayList<>();
        collect(root, layout::rootPath, pages);
        Integer tokenSet = format == BuiltInFormat.HTML ? LookTokens.SET_VERSION : null;
        return new PagesManifest(List.copyOf(pages), tokenSet, null);
    }

    /** The same list, with the page What changed beside the pages of the tree; null adds nothing. */
    PagesManifest withChanges(Map<String, Object> changes) {
        return new PagesManifest(pages, tokenSet, changes);
    }

    /** The entries, one per page, in the order of the report's tree. */
    List<Map<String, Object>> pages() {
        return pages;
    }

    /** The files of the pages, relative to the report root. Several tables can be places in one file. */
    Set<String> files() {
        return filesOf(pages, changes);
    }

    /** The files of the pages that a list from an earlier run names, or none where no readable list exists. */
    static Set<String> filesListedIn(Path manifest) {
        if (!Files.isRegularFile(manifest)) {
            return Set.of();
        }
        try {
            // JSON is YAML too, so the loader of the results reads it
            Map<String, Object> document = new ContextLoader().fromYaml(manifest);
            return filesOf((List<?>) document.get("pages"), (Map<?, ?>) document.get("changes"));
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Cannot read the pages of the last report from {0}", manifest);
            return Set.of();
        }
    }

    private static Set<String> filesOf(List<?> pages, Map<?, ?> changes) {
        return Stream.concat(pages.stream().map(page -> (Map<?, ?>) page), Stream.ofNullable(changes))
                .map(entry -> (String) entry.get("href"))
                .map(href -> href.replaceFirst("#.*", ""))
                .collect(Collectors.toUnmodifiableSet());
    }

    /** The JSON document: one page per line, so a change between two reports reads as a diff. */
    String asJson() {
        String entries = pages.stream().map(Json::encode).collect(Collectors.joining(",\n    "));
        String tokens = tokenSet == null ? "" : "\n  \"tokens\": " + tokenSet + ",";
        String compared = changes == null ? "" : ",\n  \"changes\": " + Json.encode(changes);
        return "{\n  \"version\": " + VERSION + "," + tokens + "\n  \"pages\": [\n    " + entries + "\n  ]" + compared
                + "\n}\n";
    }

    private static void collect(ReportNode node, Function<ReportNode, String> hrefOf, List<Map<String, Object>> pages) {
        pages.add(entryFor(node, hrefOf));
        if (node instanceof IndexNode index) {
            index.contents().forEach(child -> collect(child, hrefOf, pages));
        }
    }

    private static Map<String, Object> entryFor(ReportNode node, Function<ReportNode, String> hrefOf) {
        PageIdentity page = PageIdentity.of(node);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("kind", page.kind());
        if (page.id() != null) {
            entry.put("id", page.id());
        }
        entry.put("path", page.path());
        entry.put("href", hrefOf.apply(node));
        entry.put("title", node.displayTitle());
        entry.put("status", statusOf(node));
        if (page.variant() != null) {
            entry.put("variant", page.variant());
        }
        return entry;
    }

    private static String statusOf(ReportNode node) {
        return switch (StatusRollup.of(node).state()) {
            case "passed" -> "pass";
            case "failed" -> "fail";
            case "known-issue" -> "known-issue";
            case "skipped" -> "skip";
            default -> "none";
        };
    }
}
