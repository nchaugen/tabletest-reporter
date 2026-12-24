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

import org.tabletest.reporter.changes.ChangeCount;
import org.tabletest.reporter.changes.ChangedTable;
import org.tabletest.reporter.changes.DescriptionChange;
import org.tabletest.reporter.changes.RunTable;
import org.tabletest.reporter.changes.TableId;
import org.tabletest.reporter.changes.WhatChanged;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Knows what the page <em>What changed</em> of a report shows: the published tables that differ
 * from the run before, each with a link to its own page.
 */
final class WhatChangedPage {

    static final String TITLE = "What changed";
    static final PageIdentity IDENTITY = new PageIdentity("changes", null, "what-changed", null);

    private final String nameOfBefore;
    private final List<Map<String, Object>> sections;
    private final ChangeCount count;
    private final int unchangedTables;

    private WhatChangedPage(
            String nameOfBefore, List<Map<String, Object>> sections, ChangeCount count, int unchangedTables) {
        this.nameOfBefore = nameOfBefore;
        this.sections = sections;
        this.count = count;
        this.unchangedTables = unchangedTables;
    }

    /**
     * Compares the run of the report with the earlier runs. The runs are compared whole, and the
     * publish selection then decides which of the tables the page shows.
     *
     * @param published the tree that the report publishes
     * @param now the whole tree of the run
     * @param layout where the report shows each table
     */
    static WhatChangedPage of(ReportNode published, ReportNode now, EarlierRuns earlierRuns, PageLayout layout) {
        ReportNode before = ReportTree.process(earlierRuns.before());
        List<ChangedTable> changed = WhatChanged.between(
                tablesIn(before),
                tablesIn(now),
                earlierRuns.failedRuns().stream().map(WhatChangedPage::tablesOf).toList());
        Map<TableId, Placed> places = new LinkedHashMap<>();
        Map<String, ReportNode> suites = new HashMap<>();
        collect(published, null, places, suites);

        List<Object> order = new ArrayList<>();
        orderOf(published, order);
        Map<Integer, List<Map<String, Object>>> sections = new TreeMap<>();
        ChangeCount count = ChangeCount.NONE;
        for (Map.Entry<String, String> suite :
                changedDescriptions(suitesIn(before), suitesIn(now)).entrySet()) {
            ReportNode place = suites.get(suite.getKey());
            if (place != null) {
                add(
                        sections,
                        order.indexOf(suite.getKey()),
                        suiteModel(suite.getKey(), suite.getValue(), place, layout.rootPath(place)));
                count = count.plus(ChangeCount.CHANGED_SUITE);
            }
        }
        int shownNow = 0;
        for (ChangedTable table : changed) {
            Placed place = places.get(table.id());
            ReportNode suite =
                    place != null ? place.suite() : suites.get(table.id().testClass());
            if (place == null
                    && (suite == null || !"removed".equals(table.model().get("change")))) {
                continue;
            }
            Map<String, Object> model = new HashMap<>(table.model());
            model.put("kind", "table");
            model.put("id", testIdOf(table.id()));
            model.put("variant", table.id().variant());
            model.put("address", table.id().address());
            model.put("suite", suite == null ? null : NavModel.label(suite));
            model.put("href", place == null ? null : layout.rootPath(place.table()));
            add(sections, place == null ? order.size() : order.indexOf(table.id()), model);
            count = count.plus(table.count());
            shownNow += place == null ? 0 : 1;
        }
        return new WhatChangedPage(
                earlierRuns.beforeName(),
                sections.values().stream().flatMap(List::stream).toList(),
                count,
                places.size() - shownNow);
    }

    /** The changed suites and tables in the order of the report, and then the removed tables. */
    List<Map<String, Object>> sections() {
        return sections;
    }

    private static void add(
            Map<Integer, List<Map<String, Object>>> sections, int position, Map<String, Object> section) {
        sections.computeIfAbsent(position, key -> new ArrayList<>()).add(section);
    }

    private static Map<String, Object> suiteModel(String className, String description, ReportNode place, String href) {
        return Map.of(
                "kind",
                "suite",
                "address",
                className,
                "title",
                NavModel.label(place),
                "href",
                href,
                "description",
                description);
    }

    /** The marked description of each suite that both runs have, where the words differ. */
    private static Map<String, String> changedDescriptions(Map<String, IndexNode> before, Map<String, IndexNode> now) {
        Map<String, String> changed = new LinkedHashMap<>();
        now.forEach((className, suite) -> Optional.ofNullable(before.get(className))
                .flatMap(earlier -> DescriptionChange.between(descriptionOf(earlier), descriptionOf(suite)))
                .ifPresent(marked -> changed.put(className, marked)));
        return changed;
    }

    private static String descriptionOf(IndexNode suite) {
        return (String) suite.resource().get("description");
    }

    private static Map<String, IndexNode> suitesIn(ReportNode node) {
        Map<String, IndexNode> suites = new LinkedHashMap<>();
        if (node instanceof IndexNode index) {
            PageIdentity page = PageIdentity.of(index);
            if ("suite".equals(page.kind())) {
                suites.put(page.id(), index);
            }
            index.contents().forEach(child -> suites.putAll(suitesIn(child)));
        }
        return suites;
    }

    /** The class names and the table IDs of the report, in the order of its pages. */
    private static void orderOf(ReportNode node, List<Object> order) {
        switch (node) {
            case TableNode table -> {
                if (table.testId() != null) {
                    order.add(idOf(table));
                }
            }
            case IndexNode index -> {
                order.add(String.valueOf(PageIdentity.of(index).id()));
                index.contents().forEach(child -> orderOf(child, order));
            }
        }
    }

    /** What a reader calls the run that the page compares with, or null where nobody named it. */
    String nameOfBefore() {
        return nameOfBefore;
    }

    /** The page for the list of pages: its file, the run it compares with, and a link to each table on it. */
    Map<String, Object> manifestEntry(String extension) {
        String href = IDENTITY.path() + extension;
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("href", href);
        if (nameOfBefore != null) {
            entry.put("before", nameOfBefore);
        }
        entry.put(
                "tables",
                sections.stream()
                        .filter(section -> "table".equals(section.get("kind")))
                        .map(table -> manifestEntryOf(table, href))
                        .toList());
        return entry;
    }

    private static Map<String, Object> manifestEntryOf(Map<String, Object> table, String href) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", table.get("id"));
        if (table.get("variant") != null) {
            entry.put("variant", table.get("variant"));
        }
        entry.put("href", href + "#" + table.get("address"));
        return entry;
    }

    /** What the page holds, in short texts such as {@code 3 new rows}. */
    List<String> summary() {
        List<String> counts = count.texts();
        String unchanged = unchangedTables + (unchangedTables == 1 ? " table" : " tables") + " unchanged";
        return Stream.concat(
                        counts.isEmpty() ? Stream.of("Nothing changed") : counts.stream(),
                        unchangedTables == 0 ? Stream.empty() : Stream.of(unchanged))
                .toList();
    }

    private record Placed(TableNode table, ReportNode suite) {}

    private static void collect(
            ReportNode node, ReportNode parent, Map<TableId, Placed> places, Map<String, ReportNode> suites) {
        switch (node) {
            case TableNode table -> {
                if (table.testId() != null) {
                    places.put(idOf(table), new Placed(table, parent));
                }
            }
            case IndexNode index -> {
                PageIdentity page = PageIdentity.of(index);
                if ("suite".equals(page.kind())) {
                    suites.put(page.id(), index);
                }
                index.contents().forEach(child -> collect(child, index, places, suites));
            }
        }
    }

    private static List<RunTable> tablesOf(Path directory) {
        return tablesIn(ReportTree.process(directory));
    }

    /** A table whose input names no test method has no key to find it by in another run. */
    private static List<RunTable> tablesIn(ReportNode node) {
        return switch (node) {
            case null -> List.of();
            case TableNode table ->
                table.testId() == null ? List.of() : List.of(new RunTable(idOf(table), table.resource()));
            case IndexNode index ->
                index.contents().stream()
                        .flatMap(child -> tablesIn(child).stream())
                        .toList();
        };
    }

    private static String testIdOf(TableId id) {
        return id.testClass() + "#" + id.method();
    }

    private static TableId idOf(TableNode table) {
        int separator = table.testId().lastIndexOf('#');
        return new TableId(
                table.testId().substring(0, separator), table.testId().substring(separator + 1), table.variant());
    }
}
