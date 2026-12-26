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

/**
 * Records the result of a single test case.
 *
 * @param rowIndex     The position of the test case in the run of its table (1-based). With
 *                     value-set expansion a table row gives several test cases, so this does not
 *                     map 1:1 to table rows
 * @param status       Whether the test case passed, failed, has a known issue or was skipped
 * @param cause        The exception of a test case that did not pass, null if passed
 * @param displayName  The display name of the test case
 * @param comparedCell The cell that the failure of the test case is about. Null when the case did
 *                     not fail, or when its failure does not tell
 * @param statedRow    The position of the data row that the runner states for the test case
 *                     (1-based). Null when the runner states none
 */
public record RowResult(
        int rowIndex,
        ResultStatus status,
        Throwable cause,
        String displayName,
        ComparedCell comparedCell,
        Integer statedRow) {

    public RowResult(int rowIndex, ResultStatus status, Throwable cause, String displayName) {
        this(rowIndex, status, cause, displayName, null, null);
    }

    public RowResult(int rowIndex, boolean passed, Throwable cause, String displayName) {
        this(rowIndex, passed ? ResultStatus.PASSED : ResultStatus.FAILED, cause, displayName);
    }

    /** The same result, with the cell that its failure is about. */
    RowResult about(ComparedCell cell) {
        return new RowResult(rowIndex, status, cause, displayName, cell, statedRow);
    }

    /** The same result, with the data row that the runner states for its test case. */
    RowResult inRow(int row) {
        return new RowResult(rowIndex, status, cause, displayName, comparedCell, row);
    }

    public boolean passed() {
        return status == ResultStatus.PASSED;
    }

    /**
     * @return what the test case failed with, which a known issue wraps with its reason. Null when
     * the case passed or was skipped
     */
    Throwable failure() {
        return switch (status) {
            case FAILED -> cause;
            case KNOWN_ISSUE -> cause == null ? null : cause.getCause();
            case PASSED, SKIPPED -> null;
        };
    }
}
