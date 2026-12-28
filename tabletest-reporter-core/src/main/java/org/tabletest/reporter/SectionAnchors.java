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

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.stream.Collectors.groupingBy;

/**
 * Knows the anchor of each section of a single-file report, and gives no two parts of the page the
 * same one.
 *
 * <p>An anchor is the path of the node. A nested class can have the path of a table beside it, and a
 * path can be a name that the page uses itself. The table then keeps the anchor, and a section whose
 * anchor is in use gets the first free number.
 */
final class SectionAnchors {

    private static final String START_OF_THE_PAGE = "top";

    /** The ids in {@code single.html.peb} and in the macros that it uses. */
    private static final Set<String> IDS_OF_THE_PAGE = Set.of(
            START_OF_THE_PAGE, "key-help", "nav-toggle", "report-search", "search-results", "site-nav", "theme-toggle");

    /** The anchors by the file that each node has in a report of several pages, which no two nodes share. */
    private final Map<String, String> anchorsByFile;

    private SectionAnchors(Map<String, String> anchorsByFile) {
        this.anchorsByFile = Map.copyOf(anchorsByFile);
    }

    static SectionAnchors of(ReportNode root) {
        Map<String, List<ReportNode>> nodesByName = nodesBelow(root).collect(groupingBy(SectionAnchors::nameOf));
        Set<String> taken = new HashSet<>(IDS_OF_THE_PAGE);
        taken.addAll(nodesByName.keySet());

        Map<String, String> anchorsByFile = new HashMap<>();
        anchorsByFile.put(fileOf(root), START_OF_THE_PAGE);
        nodesByName.forEach((name, nodes) -> anchorsByFile.putAll(anchorsOfNodesNamed(name, nodes, taken)));
        return new SectionAnchors(anchorsByFile);
    }

    private static Map<String, String> anchorsOfNodesNamed(String name, List<ReportNode> nodes, Set<String> taken) {
        List<ReportNode> tablesFirst = nodes.stream()
                .sorted(Comparator.comparing(node -> !(node instanceof TableNode)))
                .toList();
        List<String> anchors = Stream.concat(
                        IDS_OF_THE_PAGE.contains(name) ? Stream.empty() : Stream.of(name), FreeNames.of(name, taken))
                .limit(nodes.size())
                .toList();
        Map<String, String> anchorsByFile = new HashMap<>();
        IntStream.range(0, anchors.size()).forEach(i -> anchorsByFile.put(fileOf(tablesFirst.get(i)), anchors.get(i)));
        return anchorsByFile;
    }

    private static Stream<ReportNode> nodesBelow(ReportNode node) {
        return node instanceof IndexNode index
                ? index.contents().stream().flatMap(child -> Stream.concat(Stream.of(child), nodesBelow(child)))
                : Stream.empty();
    }

    private static String nameOf(ReportNode node) {
        return node.pagePath().replace("/", "__");
    }

    private static String fileOf(ReportNode node) {
        return node.file("");
    }

    /** The anchor of the section for a node. The root is not a section: it is the page itself. */
    String anchorOf(ReportNode node) {
        return anchorsByFile.get(fileOf(node));
    }

    String hrefOf(ReportNode node) {
        return "#" + anchorOf(node);
    }
}
