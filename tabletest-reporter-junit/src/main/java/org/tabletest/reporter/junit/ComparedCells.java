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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Finds the cell that a failed test case is about. A failure does not name a column, so the value
 * that it expected must tell: the cell is the one expectation cell of the row of the case that the
 * failure states as its expected value.
 */
final class ComparedCells {

    private static final String EXPECTATION = CellRole.EXPECTATION.token();
    private static final String LINES = "lines";

    private final Table table;
    private final ColumnRoles columnRoles;
    private final DeclaredColumnRoles declaredColumnRoles;
    private final ExpandingColumns expandingColumns;

    ComparedCells(
            Table table,
            ColumnRoles columnRoles,
            DeclaredColumnRoles declaredColumnRoles,
            ExpandingColumns expandingColumns) {
        this.table = table;
        this.columnRoles = columnRoles;
        this.declaredColumnRoles = declaredColumnRoles;
        this.expandingColumns = expandingColumns;
    }

    /**
     * @param results the results of the table's run
     * @return each result, with the cell that its failure is about where the failure tells
     */
    List<RowResult> foundFor(List<RowResult> results) {
        Map<Integer, Row> rows = rowsByCase(results);
        return results.stream()
                .map(result -> Optional.ofNullable(rows.get(result.rowIndex()))
                        .flatMap(row -> cellOf(result, row))
                        .map(result::about)
                        .orElse(result))
                .toList();
    }

    /** The row of each test case that certainly belongs to a row, by the position of the case in the run. */
    private Map<Integer, Row> rowsByCase(List<RowResult> results) {
        RowCases cases = RowCases.of(table, expandingColumns);
        Map<Integer, Row> rows = new HashMap<>();
        IntStream.range(0, table.rows().size())
                .forEach(row -> cases.resultsOf(row, results)
                        .forEach(result ->
                                rows.put(result.rowIndex(), table.rows().get(row))));
        return rows;
    }

    private Optional<ComparedCell> cellOf(RowResult result, Row row) {
        return ComparedValues.of(result.failure()).flatMap(compared -> {
            List<Integer> stated = IntStream.range(0, table.columnCount())
                    .filter(this::isExpectation)
                    .filter(column -> StatedValue.states(compared.expected(), cellOf(row, column)))
                    .boxed()
                    .toList();
            return stated.size() == 1
                    ? Optional.of(new ComparedCell(
                            stated.get(0) + 1,
                            StatedValue.asCell(compared.actual(), compared.expected(), cellOf(row, stated.get(0)))))
                    : Optional.empty();
        });
    }

    private boolean isExpectation(int column) {
        return columnRoles.roleFor(column).contains(CellRole.EXPECTATION)
                || declaredColumnRoles.rolesFor(column).contains(EXPECTATION);
    }

    /** A cell of a {@code @Lines} column with one value has one line. */
    private Object cellOf(Row row, int column) {
        Object value = row.value(column);
        return value instanceof String && declaredColumnRoles.rolesFor(column).contains(LINES) ? List.of(value) : value;
    }
}
