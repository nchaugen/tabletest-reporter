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
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Compares the tables of two runs, and finds the same table in the failed runs between them. A
 * table is known by its test class and method, so it keeps its history under a new title.
 */
final class SpecChanges {

    private SpecChanges() {}

    /**
     * @param before     the tables of the run before the work
     * @param now        the tables of the run now
     * @param failedRuns the tables of each failed run of the work, the earliest run first
     * @return the tables now in their order, and then the removed tables
     */
    static List<TableChange> between(
            List<RecordedTable> before, List<RecordedTable> now, List<List<RecordedTable>> failedRuns) {
        return Stream.concat(
                        now.stream()
                                .map(table -> TableChange.between(
                                        sameTable(table, before),
                                        Optional.of(table),
                                        failedRuns.stream()
                                                .flatMap(run -> sameTable(table, run).stream())
                                                .toList())),
                        removed(before, now)
                                .map(table -> TableChange.between(Optional.of(table), Optional.empty(), List.of())))
                .toList();
    }

    /** A test class with no table now did not run, for example in a run of one class. */
    private static Stream<RecordedTable> removed(List<RecordedTable> before, List<RecordedTable> now) {
        Set<String> classesThatRan = now.stream().map(RecordedTable::testClass).collect(Collectors.toSet());
        return before.stream()
                .filter(table -> classesThatRan.contains(table.testClass()))
                .filter(table -> sameTable(table, now).isEmpty());
    }

    private static Optional<RecordedTable> sameTable(RecordedTable table, List<RecordedTable> run) {
        return run.stream()
                .filter(other -> other.testClass().equals(table.testClass())
                        && other.method().equals(table.method()))
                .findFirst();
    }
}
