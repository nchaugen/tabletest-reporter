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
 * Finds the test cases of a data row by the row that the runner states for each case. A case with
 * no stated row belongs to no row: it comes from another source of test cases.
 */
final class CasesByStatedRow implements RowCases {

    private final List<RowResult> results;

    CasesByStatedRow(List<RowResult> results) {
        this.results = results;
    }

    @Override
    public List<RowResult> resultsOf(int rowIndex) {
        return results.stream()
                .filter(result ->
                        result.statedRow() != null && result.statedRow().position() == rowIndex + 1)
                .toList();
    }

    /** A row with no result is not known here: the runner states a row together with a case of it. */
    @Override
    public boolean hasAResultOfEachCase(int rowIndex) {
        List<RowResult> results = resultsOf(rowIndex);
        return results.stream()
                .findFirst()
                .filter(result -> casesOf(results) == result.statedRow().caseCount())
                .isPresent();
    }

    private static long casesOf(List<RowResult> results) {
        return results.stream().map(RowResult::rowIndex).distinct().count();
    }
}
