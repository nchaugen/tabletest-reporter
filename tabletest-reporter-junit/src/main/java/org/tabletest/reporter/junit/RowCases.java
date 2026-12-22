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
package org.tabletest.reporter.junit;

import org.tabletest.parser.Row;
import org.tabletest.parser.Table;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Knows which test cases of a run belong to each data row of a table. The runner makes the cases
 * of a row before the cases of the next row, and a row with value sets gives one case for each
 * combination of their values, so the position of a case in the run names its row.
 */
final class RowCases {
    private final List<Integer> caseCounts;

    private RowCases(List<Integer> caseCounts) {
        this.caseCounts = caseCounts;
    }

    static RowCases of(Table table, ExpandingColumns expandingColumns) {
        return new RowCases(table.rows().stream()
                .map(row -> caseCountOf(row, table.columnCount(), expandingColumns))
                .toList());
    }

    /**
     * @param rowIndex 0-based index of the data row
     * @return the number of test cases the row gives
     */
    int countOf(int rowIndex) {
        return caseCounts.get(rowIndex);
    }

    /**
     * The results of the cases that certainly belong to the row. A value set can give fewer cases
     * than its cell shows, as {@code {0xF, 15}} does for a number. In a run with fewer cases than the
     * table shows, a row is therefore certain of its first case only, and a row below a value set is
     * certain of none.
     *
     * @param rowIndex 0-based index of the data row
     * @param results  the results of the table's run
     * @return the results of the cases of the row
     */
    List<RowResult> resultsOf(int rowIndex, List<RowResult> results) {
        List<Integer> rowsAbove = caseCounts.subList(0, rowIndex);
        boolean everyCaseRan = lastCaseOf(results) >= sumOf(caseCounts);
        if (!everyCaseRan && rowsAbove.stream().anyMatch(count -> count > 1)) {
            return List.of();
        }
        int firstCase = sumOf(rowsAbove) + 1;
        int lastCase = everyCaseRan ? sumOf(rowsAbove) + countOf(rowIndex) : firstCase;
        return results.stream()
                .filter(result -> result.rowIndex() >= firstCase && result.rowIndex() <= lastCase)
                .toList();
    }

    private static int lastCaseOf(List<RowResult> results) {
        return results.stream().mapToInt(RowResult::rowIndex).max().orElse(0);
    }

    private static int sumOf(List<Integer> counts) {
        return counts.stream().mapToInt(Integer::intValue).sum();
    }

    private static int caseCountOf(Row row, int columnCount, ExpandingColumns expandingColumns) {
        return IntStream.range(0, columnCount)
                .filter(expandingColumns::expands)
                .mapToObj(row::value)
                .filter(Set.class::isInstance)
                .mapToInt(valueSet -> ((Set<?>) valueSet).size())
                .reduce(1, (cases, values) -> cases * values);
    }
}
