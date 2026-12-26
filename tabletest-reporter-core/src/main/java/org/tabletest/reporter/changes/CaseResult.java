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
import java.util.Map;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * What one recorded test case ended with.
 */
sealed interface CaseResult {

    record Passed() implements CaseResult {}

    /**
     * A failure or a known issue that names the cell it is about: the position of the column, from
     * 0, and the value that the code gave in place of the cell.
     */
    record GaveInColumn(int column, Object value, String message) implements CaseResult {

        /** A failure about a column that the other columns do not have keeps its message only. */
        @Override
        public CaseResult arrangedAs(List<OptionalInt> sources) {
            return IntStream.range(0, sources.size())
                    .filter(position -> sources.get(position).equals(OptionalInt.of(column)))
                    .<CaseResult>mapToObj(position -> new GaveInColumn(position, value, message))
                    .findFirst()
                    .orElseGet(() -> new FailedWithMessage(message));
        }
    }

    /** A failure or a known issue with a message only. */
    record FailedWithMessage(String message) implements CaseResult {}

    /** The case did not run to its end, so it says nothing about the code. */
    record DidNotRun() implements CaseResult {}

    /**
     * The same result for the table with its columns in another order.
     *
     * @param sources for each column of the other order, the position that it has in this table
     */
    default CaseResult arrangedAs(List<OptionalInt> sources) {
        return this;
    }

    /**
     * Reads a row result of a table document. The writer of the document says which column a failure
     * is about. The texts of the two values that the assertion compared are for a person.
     */
    static CaseResult parse(Map<?, ?> rowResult) {
        if (Boolean.TRUE.equals(rowResult.get("passed"))) {
            return new Passed();
        }
        if ("skipped".equals(rowResult.get("status"))) {
            return new DidNotRun();
        }
        String message = textOf(rowResult.get("errorMessage"));
        return rowResult.get("expectedColumn") instanceof Number column && rowResult.containsKey("actualValue")
                ? new GaveInColumn(column.intValue() - 1, rowResult.get("actualValue"), message)
                : new FailedWithMessage(message);
    }

    private static String textOf(Object value) {
        return value == null ? null : value.toString();
    }
}
