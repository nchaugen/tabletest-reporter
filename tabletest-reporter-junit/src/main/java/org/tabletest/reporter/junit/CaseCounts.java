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
 * Knows how many test cases each data row of a table shows: one for each combination of the values
 * of its expanding sets. The runner can make fewer cases than a row shows, as {@code {0xF, 15}}
 * is one case for a number.
 */
final class CaseCounts {

    private final List<Integer> counts;

    private CaseCounts(List<Integer> counts) {
        this.counts = counts;
    }

    static CaseCounts of(Table table, ExpandingColumns expandingColumns) {
        return new CaseCounts(table.rows().stream()
                .map(row -> countOf(row, table.columnCount(), expandingColumns))
                .toList());
    }

    /**
     * @param rowIndex 0-based index of the data row
     * @return the number of test cases that the row shows
     */
    int of(int rowIndex) {
        return counts.get(rowIndex);
    }

    /**
     * @param rowIndex 0-based index of the data row
     * @return the number of test cases that the rows above the row show
     */
    int above(int rowIndex) {
        return sumOf(counts.subList(0, rowIndex));
    }

    /**
     * @param rowIndex 0-based index of the data row
     * @return true if a row above the row shows more than one test case
     */
    boolean hasSeveralCasesInARowAbove(int rowIndex) {
        return counts.subList(0, rowIndex).stream().anyMatch(count -> count > 1);
    }

    int total() {
        return sumOf(counts);
    }

    private static int sumOf(List<Integer> counts) {
        return counts.stream().mapToInt(Integer::intValue).sum();
    }

    private static int countOf(Row row, int columnCount, ExpandingColumns expandingColumns) {
        return IntStream.range(0, columnCount)
                .filter(expandingColumns::expands)
                .mapToObj(row::value)
                .filter(Set.class::isInstance)
                .mapToInt(valueSet -> ((Set<?>) valueSet).size())
                .reduce(1, (cases, values) -> cases * values);
    }
}
