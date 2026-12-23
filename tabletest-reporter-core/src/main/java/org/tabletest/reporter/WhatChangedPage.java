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
import org.tabletest.reporter.changes.RunTable;
import org.tabletest.reporter.changes.TableId;
import org.tabletest.reporter.changes.WhatChanged;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Knows what the page <em>What changed</em> of a report shows: the published tables that differ
 * from the run before, each with a link to its own page.
 */
final class WhatChangedPage {

    static final String TITLE = "What changed";
    static final PageIdentity IDENTITY = new PageIdentity("changes", null, "what-changed", null);

    private final List<Map<String, Object>> tables;
    private final ChangeCount count;
    private final int unchangedTables;

    private WhatChangedPage(List<Map<String, Object>> tables, ChangeCount count, int unchangedTables) {
        this.tables = tables;
        this.count = count;
        this.unchangedTables = unchangedTables;
    }

    /**
     * Compares the run of the report with the earlier runs. The runs are compared whole, and the
     * publish selection then decides which of the tables the page shows.
     *
     * @param published the tree that the report publishes
     * @param now the whole tree of the run
     */
    static WhatChangedPage of(ReportNode published, ReportNode now, EarlierRuns earlierRuns) {
        List<ChangedTable> changed = WhatChanged.between(
                tablesOf(earlierRuns.before()),
                tablesIn(now),
                earlierRuns.failedRuns().stream().map(WhatChangedPage::tablesOf).toList());
        Map<TableId, Placed> places = new LinkedHashMap<>();
        Map<String, ReportNode> suites = new HashMap<>();
        collect(published, null, places, suites);

        List<Map<String, Object>> tables = new ArrayList<>();
        ChangeCount count = ChangeCount.NONE;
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
            model.put("address", table.id().address());
            model.put("suite", suite == null ? null : NavModel.label(suite));
            model.put("href", place == null ? null : NavLinks.rootPath(place.table()));
            tables.add(model);
            count = count.plus(table.count());
            shownNow += place == null ? 0 : 1;
        }
        return new WhatChangedPage(List.copyOf(tables), count, places.size() - shownNow);
    }

    List<Map<String, Object>> tables() {
        return tables;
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

    private static TableId idOf(TableNode table) {
        int separator = table.testId().lastIndexOf('#');
        return new TableId(
                table.testId().substring(0, separator), table.testId().substring(separator + 1), table.variant());
    }
}
