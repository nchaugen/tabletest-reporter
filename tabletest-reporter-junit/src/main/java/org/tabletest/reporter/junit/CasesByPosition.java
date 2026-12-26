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

import java.util.List;

/**
 * Finds the test cases of a data row by their position in the run. The runner makes the cases of a
 * row before the cases of the next row, and a row with value sets gives one case for each
 * combination of their values, so the position of a case names its row.
 */
final class CasesByPosition implements RowCases {

    private final CaseCounts caseCounts;
    private final List<RowResult> results;

    CasesByPosition(CaseCounts caseCounts, List<RowResult> results) {
        this.caseCounts = caseCounts;
        this.results = results;
    }

    /**
     * A value set can give fewer cases than its cell shows, as {@code {0xF, 15}} does for a number.
     * In a run with fewer cases than the table shows, a row is therefore certain of its first case
     * only, and a row below a value set is certain of none.
     */
    @Override
    public List<RowResult> resultsOf(int rowIndex) {
        boolean everyCaseRan = lastCase() >= caseCounts.total();
        if (!everyCaseRan && caseCounts.hasSeveralCasesInARowAbove(rowIndex)) {
            return List.of();
        }
        int firstCase = caseCounts.above(rowIndex) + 1;
        int lastCase = everyCaseRan ? caseCounts.above(rowIndex) + caseCounts.of(rowIndex) : firstCase;
        return results.stream()
                .filter(result -> result.rowIndex() >= firstCase && result.rowIndex() <= lastCase)
                .toList();
    }

    @Override
    public boolean hasAResultOfEachCase(int rowIndex) {
        return resultsOf(rowIndex).stream().map(RowResult::rowIndex).distinct().count() == caseCounts.of(rowIndex);
    }

    private int lastCase() {
        return results.stream().mapToInt(RowResult::rowIndex).max().orElse(0);
    }
}
