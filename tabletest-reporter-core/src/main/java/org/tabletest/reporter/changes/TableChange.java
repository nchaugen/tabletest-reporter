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
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A table of the run now with the same table of the run before, and the changes of its rows. One
 * of the two is absent for a new or a removed table.
 */
record TableChange(Optional<RecordedTable> before, Optional<RecordedTable> now, List<ComparedRow> rows) {

    /** A change of a row, with what the old code gave for each of its test cases now. */
    record ComparedRow(RowChange row, List<OldResult> oldResults) {

        /** Whether the row was edited, or holds now and did not before, or the other way round. */
        boolean isNews() {
            if (row.change() != Change.UNCHANGED) {
                return true;
            }
            List<RecordedCase> cases = row.now().orElseThrow().cases();
            return IntStream.range(0, cases.size())
                    .anyMatch(position -> isAnotherOutcome(
                            oldResults.get(position), cases.get(position).result()));
        }

        private static boolean isAnotherOutcome(OldResult before, CaseResult now) {
            boolean failsNow = now instanceof CaseResult.ComparedValues || now instanceof CaseResult.FailedWithMessage;
            return switch (before) {
                case OldResult.Same same -> failsNow;
                case OldResult.Gave gave -> now instanceof CaseResult.Passed;
                case OldResult.Failed failed -> now instanceof CaseResult.Passed;
                case OldResult.NotRecorded notRecorded -> false;
            };
        }
    }

    static TableChange between(
            Optional<RecordedTable> before, Optional<RecordedTable> now, List<RecordedTable> failedRuns) {
        if (now.isEmpty()) {
            return new TableChange(
                    before,
                    now,
                    before.stream()
                            .flatMap(table -> table.rows().stream())
                            .map(row -> new ComparedRow(new RowChange(Optional.of(row), Optional.empty()), List.of()))
                            .toList());
        }
        RecordedTable table = now.get();
        OldCode oldCode =
                new OldCode(Stream.concat(before.stream(), failedRuns.stream()).toList());
        List<RowChange> rows = before.map(earlier -> RowPairing.of(earlier, table))
                .orElseGet(() -> table.rows().stream()
                        .map(row -> new RowChange(Optional.empty(), Optional.of(row)))
                        .toList());
        return new TableChange(
                before,
                now,
                rows.stream()
                        .map(change -> new ComparedRow(
                                change,
                                change.now()
                                        .map(row -> oldCode.resultsFor(table, row))
                                        .orElse(List.of())))
                        .toList());
    }

    /** The description with its changed words marked, where both runs have the table and the words differ. */
    Optional<String> description() {
        return before.flatMap(earlier ->
                now.flatMap(current -> DescriptionChange.between(earlier.description(), current.description())));
    }

    /** Whether some run has a result of the old code for a row that the reader sees. */
    boolean hasOldResults() {
        return rows.stream()
                .filter(ComparedRow::isNews)
                .flatMap(row -> row.oldResults().stream())
                .anyMatch(result -> !(result instanceof OldResult.NotRecorded));
    }

    boolean isNews() {
        return change() != Change.UNCHANGED || rows.stream().anyMatch(ComparedRow::isNews);
    }

    Change change() {
        if (before.isEmpty()) {
            return Change.NEW;
        }
        if (now.isEmpty()) {
            return Change.REMOVED;
        }
        boolean same = before.get().title().equals(now.get().title())
                && description().isEmpty()
                && before.get().columns().equals(now.get().columns())
                && rows.stream().allMatch(compared -> compared.row().change() == Change.UNCHANGED);
        return same ? Change.UNCHANGED : Change.CHANGED;
    }
}
