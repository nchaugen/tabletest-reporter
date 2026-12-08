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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The list of every page of one report, for a build-time tool that joins the report to its own
 * site: each page's kind, ID, path, file, title and status. The reporter writes it as
 * {@value #FILE_NAME} at the report root, in every format. A single-file report writes none: it
 * is one file by promise, and a site that links pages uses the default mode.
 *
 * <p>A script on a report page does not need it: the page carries its own identity on its
 * {@code <html>} element.
 */
final class PagesManifest {

    static final String FILE_NAME = "tabletest-pages.json";

    private static final int VERSION = 1;

    private final List<Map<String, Object>> pages;

    private PagesManifest(List<Map<String, Object>> pages) {
        this.pages = pages;
    }

    /** The manifest of a report that writes one file per page in the given format. */
    static PagesManifest ofPages(ReportNode root, Format format) {
        Function<ReportNode, String> hrefOf = node -> fileOf(node, format);
        List<Map<String, Object>> pages = new ArrayList<>();
        collect(root, hrefOf, pages);
        return new PagesManifest(List.copyOf(pages));
    }

    /** The entries, one per page, in the order of the report's tree. */
    List<Map<String, Object>> pages() {
        return pages;
    }

    /** The JSON document: one page per line, so a change between two reports reads as a diff. */
    String asJson() {
        String entries = pages.stream().map(Json::encode).collect(Collectors.joining(",\n    "));
        return "{\n  \"version\": " + VERSION + ",\n  \"pages\": [\n    " + entries + "\n  ]\n}\n";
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

    private static String fileOf(ReportNode node, Format format) {
        String path = PageIdentity.of(node).path();
        return switch (node) {
            case IndexNode index -> (path.isEmpty() ? "index" : path + "/index") + format.extension();
            case TableNode table -> path + format.extension();
        };
    }

    private static String statusOf(ReportNode node) {
        return switch (StatusRollup.of(node).state()) {
            case "passed" -> "pass";
            case "failed" -> "fail";
            default -> "none";
        };
    }
}
