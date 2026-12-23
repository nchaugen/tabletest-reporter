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
package org.tabletest.reporter.changes;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Finds the tables that changed between two test runs, with what the old code gave for their rows.
 */
public final class WhatChanged {

    private WhatChanged() {}

    /**
     * @param before     the tables of the run before the work
     * @param now        the tables of the run now
     * @param failedRuns the tables of each failed run of the work, the earliest run first
     * @return the tables that a reader must see: those now in their order, and then the removed ones
     */
    public static List<ChangedTable> between(
            List<RunTable> before, List<RunTable> now, List<List<RunTable>> failedRuns) {
        return SpecChanges.between(
                        recorded(before),
                        recorded(now),
                        failedRuns.stream().map(WhatChanged::recorded).toList())
                .stream()
                .filter(TableChange::isNews)
                .map(change -> view(change, change.now().isPresent() ? now : before))
                .toList();
    }

    private static List<RecordedTable> recorded(List<RunTable> run) {
        return run.stream().map(RecordedTable::parse).toList();
    }

    private static ChangedTable view(TableChange change, List<RunTable> run) {
        TableId id = change.now().or(change::before).orElseThrow().id();
        Optional<Map<String, Object>> document =
                run.stream().filter(table -> table.id().equals(id)).findFirst().map(RunTable::document);
        TableView view = new TableView(change, document.orElseThrow());
        return new ChangedTable(id, view.count(), view.toModel());
    }
}
