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
import java.util.Set;
import java.util.stream.Stream;

/**
 * Decides the result role of each data row from the results of the row's test cases. A row with
 * value sets has several cases, and its role states them together.
 */
public class RowRoles {

    public static final RowRoles NO_ROLES = new RowRoles(RowCases.UNKNOWN);

    private final RowCases rowCases;

    RowRoles(RowCases rowCases) {
        this.rowCases = rowCases;
    }

    public RowRoles(Table table, List<RowResult> rowResults, ExpandingColumns expandingColumns) {
        this(RowCases.byPosition(table, expandingColumns, rowResults));
    }

    /**
     * Returns the result role of a row. The row has failed when one of its cases failed. If none
     * failed, it has a known issue when one of its cases has one, and otherwise it is skipped when
     * one of its cases was skipped. It has passed when every one of its cases passed. A row with a
     * case that has no result is not passed.
     *
     * @param rowIndex 0-based table row index
     * @return Set containing the PASSED, FAILED, KNOWN_ISSUE or SKIPPED role, or empty set when the row has no role
     */
    public Set<CellRole> roleFor(int rowIndex) {
        List<RowResult> results = rowCases.resultsOf(rowIndex);
        return Stream.of(ResultStatus.FAILED, ResultStatus.KNOWN_ISSUE, ResultStatus.SKIPPED)
                .filter(status -> results.stream().anyMatch(result -> result.status() == status))
                .findFirst()
                .map(status -> Set.of(status.role()))
                .orElseGet(() -> rowCases.hasAResultOfEachCase(rowIndex) ? Set.of(CellRole.PASSED) : Set.of());
    }
}
