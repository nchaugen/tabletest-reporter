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

import org.opentest4j.TestAbortedException;
import org.tabletest.parser.Row;
import org.tabletest.parser.Table;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * Knows the results of a table whose test method is disabled. JUnit gives such a method no
 * invocation, so each test case that the table shows has a skipped result here.
 */
final class DisabledTable {

    private final Table table;
    private final OptionalInt scenarioColumn;
    private final CaseCounts caseCounts;

    DisabledTable(Table table, ColumnRoles columnRoles, ExpandingColumns expandingColumns) {
        this.table = table;
        this.scenarioColumn = columnRoles.scenarioIndex();
        this.caseCounts = CaseCounts.of(table, expandingColumns);
    }

    /**
     * @param reason the reason why the method is disabled, or empty if the test states none
     */
    List<RowResult> skippedResults(Optional<String> reason) {
        List<Row> rowOfEachCase = IntStream.range(0, table.rows().size())
                .boxed()
                .flatMap(rowIndex -> IntStream.range(0, caseCounts.of(rowIndex))
                        .mapToObj(ignored -> table.rows().get(rowIndex)))
                .toList();
        return IntStream.rangeClosed(1, rowOfEachCase.size())
                .mapToObj(position -> new RowResult(
                        position,
                        ResultStatus.SKIPPED,
                        reason.map(TestAbortedException::new).orElse(null),
                        displayName(position, rowOfEachCase.get(position - 1))))
                .toList();
    }

    private String displayName(int position, Row row) {
        String index = "[" + position + "]";
        return scenarioColumn.isPresent() ? index + " " + row.value(scenarioColumn.getAsInt()) : index;
    }

    /**
     * JUnit gives a {@code @Disabled} with no text a reason of its own, which names the method.
     *
     * @return the reason that the test states
     */
    static Optional<String> statedReason(Method method, Optional<String> reason) {
        return reason.filter(text -> !text.equals(method + " is @Disabled"));
    }
}
