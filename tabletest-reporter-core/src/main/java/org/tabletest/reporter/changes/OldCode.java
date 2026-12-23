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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Knows what the old code gave for the inputs of a table, from the runs that recorded it. A test
 * case that passed gave the values that it expected then, and a failure states what it got.
 */
final class OldCode {

    private final List<RecordedTable> runs;

    /**
     * @param runs the same table in each recorded run, the earliest run first
     */
    OldCode(List<RecordedTable> runs) {
        this.runs = List.copyOf(runs);
    }

    /**
     * @return the old result of each test case of the row, in the order of its cases
     */
    List<OldResult> resultsFor(RecordedTable table, RecordedRow row) {
        List<RecordedTable> comparable = runs.stream()
                .filter(run -> run.hasTheInputsOf(table.columns()))
                .map(run -> run.arrangedAs(table.columns()))
                .toList();
        return row.cases().stream()
                .map(testCase -> resultFor(testCase.values(), comparable))
                .toList();
    }

    private static OldResult resultFor(List<Object> values, List<RecordedTable> runs) {
        return runs.stream()
                .flatMap(run -> resultIn(run, values).stream())
                .findFirst()
                .orElseGet(OldResult.NotRecorded::new);
    }

    private static Optional<OldResult> resultIn(RecordedTable run, List<Object> values) {
        return caseWithTheInputs(run, values).flatMap(old -> resultOf(old, values, run.columns()));
    }

    /** A table without inputs has only the scenario name to know a case by. */
    private static Optional<RecordedCase> caseWithTheInputs(RecordedTable run, List<Object> values) {
        Predicate<Column> key = run.columns().stream().anyMatch(Column::isInput) ? Column::isInput : Column::isScenario;
        List<RecordedCase> found = run.rows().stream()
                .flatMap(row -> row.cases().stream())
                .filter(old -> positionsOf(run.columns(), key).stream()
                        .allMatch(position -> Objects.equals(old.values().get(position), values.get(position))))
                .toList();
        return found.stream()
                .filter(old -> positionsOf(run.columns(), Column::isScenario).stream()
                        .allMatch(position -> Objects.equals(old.values().get(position), values.get(position))))
                .findFirst()
                .or(() -> found.stream().findFirst());
    }

    private static Optional<OldResult> resultOf(RecordedCase old, List<Object> valuesNow, List<Column> columns) {
        List<Integer> expectations = positionsOf(columns, Column::isExpectation);
        return switch (old.result()) {
            case CaseResult.DidNotRun didNotRun -> Optional.empty();
            case CaseResult.FailedWithMessage failed -> Optional.of(new OldResult.Failed(failed.message()));
            case CaseResult.Passed passed -> resultOfPassed(old.values(), valuesNow, expectations);
            case CaseResult.ComparedValues compared -> resultOfFailed(compared, old.values(), valuesNow, expectations);
        };
    }

    private static Optional<OldResult> resultOfPassed(
            List<Object> valuesThen, List<Object> valuesNow, List<Integer> expectations) {
        if (expectations.stream().anyMatch(position -> valuesThen.get(position) == RecordedTable.NO_CELL)) {
            return Optional.empty();
        }
        Map<Integer, Object> others = new LinkedHashMap<>();
        expectations.stream()
                .filter(position -> !Objects.equals(valuesThen.get(position), valuesNow.get(position)))
                .forEach(position -> others.put(position, valuesThen.get(position)));
        return Optional.of(others.isEmpty() ? new OldResult.Same() : new OldResult.Gave(others));
    }

    private static Optional<OldResult> resultOfFailed(
            CaseResult.ComparedValues compared,
            List<Object> valuesThen,
            List<Object> valuesNow,
            List<Integer> expectations) {
        List<Integer> stated = expectations.stream()
                .filter(position -> StatedValue.states(compared.expected(), valuesThen.get(position)))
                .toList();
        if (stated.size() != 1) {
            return Optional.of(new OldResult.Failed(compared.message()));
        }
        int column = stated.get(0);
        if (!StatedValue.states(compared.actual(), valuesNow.get(column))) {
            Map<Integer, Object> given = new LinkedHashMap<>();
            given.put(column, StatedValue.asCell(compared.actual(), compared.expected(), valuesThen.get(column)));
            return Optional.of(new OldResult.Gave(given));
        }
        return expectations.size() == 1 ? Optional.of(new OldResult.Same()) : Optional.empty();
    }

    private static List<Integer> positionsOf(List<Column> columns, Predicate<Column> kind) {
        return IntStream.range(0, columns.size())
                .filter(position -> kind.test(columns.get(position)))
                .boxed()
                .toList();
    }
}
