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

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * One table as a run recorded it: the test method it belongs to, its columns, and its rows with
 * the result of each test case.
 */
record RecordedTable(TableId id, String title, String description, List<Column> columns, List<RecordedRow> rows) {

    /** The cell of a column that the recorded table does not have. */
    static final Object NO_CELL = new Object();

    /** Reads the table document that the extension wrote for a test method. */
    static RecordedTable parse(RunTable table) {
        Map<String, Object> document = table.document();
        List<Column> columns =
                mapsIn(document.get("headers")).stream().map(Column::parse).toList();
        List<List<Map<?, ?>>> rows = rowsIn(document);
        return new RecordedTable(
                table.id(),
                String.valueOf(document.get("title")),
                (String) document.get("description"),
                columns,
                rowsWithResults(rows, resultsIn(document)));
    }

    /**
     * The same rows with the cells in the order of other columns. A column that this table does not
     * have gives {@link #NO_CELL}.
     */
    RecordedTable arrangedAs(List<Column> others) {
        List<OptionalInt> sources = ColumnPairs.of(columns, others);
        return new RecordedTable(
                id,
                title,
                description,
                others,
                rows.stream()
                        .map(row -> new RecordedRow(
                                arranged(row.cells(), sources),
                                row.cases().stream()
                                        .map(testCase -> new RecordedCase(
                                                arranged(testCase.values(), sources),
                                                testCase.result().arrangedAs(sources)))
                                        .toList()))
                        .toList());
    }

    /** Whether the table has the same inputs as other columns, so that its cases compare with theirs. */
    boolean hasTheInputsOf(List<Column> others) {
        List<OptionalInt> sources = ColumnPairs.of(columns, others);
        long inputsFound = IntStream.range(0, others.size())
                .filter(position -> others.get(position).isInput())
                .filter(position -> sources.get(position).isPresent())
                .count();
        return inputsFound == inputsIn(others) && inputsFound == inputsIn(columns);
    }

    private static long inputsIn(List<Column> columns) {
        return columns.stream().filter(Column::isInput).count();
    }

    private static List<Object> arranged(List<Object> cells, List<OptionalInt> sources) {
        return sources.stream()
                .map(source -> source.isPresent() ? cells.get(source.getAsInt()) : NO_CELL)
                .toList();
    }

    /**
     * Gives each row the results of its cases. The runner makes the cases of a row before those of
     * the next row, so the position of a result names its row. A run with another number of results
     * than the table shows cases does not tell which result belongs to which row.
     */
    private static List<RecordedRow> rowsWithResults(List<List<Map<?, ?>>> rows, List<CaseResult> results) {
        List<List<List<Object>>> casesOfRows =
                rows.stream().map(RecordedTable::casesOf).toList();
        boolean everyCaseHasAResult = casesOfRows.stream().mapToInt(List::size).sum() == results.size();
        List<RecordedRow> recorded = new ArrayList<>();
        int firstCase = 0;
        for (int row = 0; row < rows.size(); row++) {
            List<List<Object>> cases = everyCaseHasAResult ? casesOfRows.get(row) : List.of();
            int first = firstCase;
            recorded.add(new RecordedRow(
                    rows.get(row).stream().map(RecordedTable::valueOf).toList(),
                    IntStream.range(0, cases.size())
                            .mapToObj(position -> new RecordedCase(cases.get(position), results.get(first + position)))
                            .toList()));
            firstCase += cases.size();
        }
        return List.copyOf(recorded);
    }

    /** The values of each case of a row: every combination of its value sets, the last set varying first. */
    private static List<List<Object>> casesOf(List<Map<?, ?>> cells) {
        List<List<Object>> cases = List.of(List.of());
        for (Map<?, ?> cell : cells) {
            List<Object> values = isValueSet(cell)
                    ? List.copyOf((Set<?>) cell.get("value"))
                    : Collections.singletonList(valueOf(cell));
            cases = cases.stream()
                    .flatMap(earlier -> values.stream().map(value -> append(earlier, value)))
                    .toList();
        }
        return cases;
    }

    private static List<Object> append(List<Object> values, Object value) {
        List<Object> appended = new ArrayList<>(values);
        appended.add(value);
        return Collections.unmodifiableList(appended);
    }

    private static boolean isValueSet(Map<?, ?> cell) {
        return cell.get("value") instanceof Set<?> && hasRole(cell, "value-set");
    }

    /** A cell of a {@code @Lines} column with one value has one line. */
    private static Object valueOf(Map<?, ?> cell) {
        Object value = cell.get("value");
        return value instanceof String && hasRole(cell, "lines") ? List.of(value) : value;
    }

    private static boolean hasRole(Map<?, ?> cell, String role) {
        return cell.get("roles") instanceof List<?> roles && roles.contains(role);
    }

    private static List<List<Map<?, ?>>> rowsIn(Map<String, Object> document) {
        return listIn(document.get("rows")).stream().map(RecordedTable::mapsIn).toList();
    }

    private static List<CaseResult> resultsIn(Map<String, Object> document) {
        return mapsIn(document.get("rowResults")).stream()
                .sorted(Comparator.comparingInt(result -> ((Number) result.get("rowIndex")).intValue()))
                .map(CaseResult::parse)
                .toList();
    }

    private static List<Map<?, ?>> mapsIn(Object list) {
        return listIn(list).stream().<Map<?, ?>>map(item -> (Map<?, ?>) item).toList();
    }

    private static List<?> listIn(Object value) {
        return value instanceof List<?> list ? list : List.of();
    }
}
