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

import org.tabletest.parser.Table;

import java.util.List;
import java.util.function.Supplier;

/**
 * Knows which results of a run belong to each data row of a table.
 */
interface RowCases {

    /** The test cases of a table whose rows cannot be told: no result belongs to a row. */
    RowCases UNKNOWN = new RowCases() {
        @Override
        public List<RowResult> resultsOf(int rowIndex) {
            return List.of();
        }

        @Override
        public boolean hasAResultOfEachCase(int rowIndex) {
            return false;
        }
    };

    /**
     * @param results the results of the table's run
     * @return the cases of each row by their position in the run
     */
    static RowCases byPosition(Table table, ExpandingColumns expandingColumns, List<RowResult> results) {
        return new CasesByPosition(CaseCounts.of(table, expandingColumns), results);
    }

    /**
     * @param results  the results of the table's run
     * @param unstated the cases of each row for a run in which the runner states no row
     * @return the cases of each row as the runner states them, where it states the row of a case
     */
    static RowCases statedOr(List<RowResult> results, Supplier<RowCases> unstated) {
        return results.stream().anyMatch(result -> result.statedRow() != null)
                ? new CasesByStatedRow(results)
                : unstated.get();
    }

    /**
     * @param rowIndex 0-based index of the data row
     * @return the results of the cases that certainly belong to the row
     */
    List<RowResult> resultsOf(int rowIndex);

    /**
     * @param rowIndex 0-based index of the data row
     * @return true if each test case of the row has a result
     */
    boolean hasAResultOfEachCase(int rowIndex);
}
