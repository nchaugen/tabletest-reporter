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

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Knows where a reader finds each part of one report: on a page of its own, or as a section of the
 * page of its test class. Every link in a report that writes several pages comes from here.
 */
final class PageLayout {

    private static final String ANCHOR_PREFIX = "table-";

    private final String extension;

    /** The class page that holds each table, by the path of the table; empty where each table has a page. */
    private final Map<String, IndexNode> classPages;

    private PageLayout(String extension, Map<String, IndexNode> classPages) {
        this.extension = extension;
        this.classPages = Map.copyOf(classPages);
    }

    /** The layout of a report in the given format. A format of your own has a page for each table. */
    static PageLayout of(ReportNode root, Format format, PagePer pagePer) {
        Map<String, IndexNode> classPages = new HashMap<>();
        if (format instanceof BuiltInFormat && pagePer == PagePer.CLASS) {
            collectClassPages(root, classPages);
        }
        return new PageLayout(format.extension(), classPages);
    }

    private static void collectClassPages(ReportNode node, Map<String, IndexNode> classPages) {
        if (node instanceof IndexNode index) {
            if ("suite".equals(PageIdentity.of(index).kind())) {
                tablesIn(index).forEach(table -> classPages.put(table.pagePath(), index));
            }
            index.contents().forEach(child -> collectClassPages(child, classPages));
        }
    }

    private static List<TableNode> tablesIn(IndexNode index) {
        return index.contents().stream()
                .filter(TableNode.class::isInstance)
                .map(TableNode.class::cast)
                .toList();
    }

    /** The tables that the page of this node holds as sections, in reading order. */
    List<TableNode> sectionsOn(IndexNode page) {
        return tablesIn(page).stream().filter(this::isSection).toList();
    }

    /** The entries that the index of this node lists as pages: all but the sections of the page itself. */
    List<ReportNode> pagesUnder(IndexNode page) {
        return page.contents().stream().filter(child -> !isSection(child)).toList();
    }

    /** Whether the node is a section of the page of its class, and so has no page of its own. */
    boolean isSection(ReportNode node) {
        return classPageOf(node) != null;
    }

    /**
     * The class page that holds the node as a section, or null where the node has a page of its own.
     * Only a table is a section: a nested class can have the same path as a table of its outer class.
     */
    private IndexNode classPageOf(ReportNode node) {
        return node instanceof TableNode ? classPages.get(node.pagePath()) : null;
    }

    /** The place of a table on the page of its class. */
    static String anchor(ReportNode table) {
        String path = table.pagePath();
        return ANCHOR_PREFIX + path.substring(path.lastIndexOf('/') + 1);
    }

    /**
     * The link from one page to a node. A link to a section of the same page is its anchor alone, so
     * the browser does not load the page again.
     */
    String href(ReportNode fromPage, ReportNode target) {
        IndexNode classPage = classPageOf(target);
        return classPage != null && classPage.pagePath().equals(fromPage.pagePath())
                ? "#" + anchor(target)
                : href(NavLinks.pageDirectory(fromPage), target);
    }

    /** The address of a node from the root of the report. */
    String rootPath(ReportNode target) {
        return href(Path.of("."), target);
    }

    private String href(Path fromDirectory, ReportNode target) {
        IndexNode classPage = classPageOf(target);
        return classPage == null
                ? NavLinks.href(fromDirectory, target, extension)
                : NavLinks.href(fromDirectory, classPage, extension) + "#" + anchor(target);
    }
}
