package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;
import org.tabletest.parser.Table;
import org.tabletest.parser.TableParser;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The cell of a failure")
@Description("""
    A report says which cell a failed test case is about, and what the code gave in its place. These
    rules say how the recorder finds the cell.
    """)
public class ComparedCellsTest {

    @DisplayName("Finds the expected column that a failure is about")
    @Description("""
        The one row of the table failed. A failure does not name a column, so the value that it
        expected must tell. A column counts from 1.
        """)
    @TableTest("""
        Scenario                       | Table                                    | Failure                            | Column? | Value The Code Gave?
        Expected the fare              | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'expected: <50> but was: <40>'     | 2       | 40
        Expected the zone              | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'expected: <East> but was: <West>' | 3       | West
        Expected a value of no cell    | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'expected: <3> but was: <2>'       |         |
        Both columns have the value    | ['Km | Fare? | Zone?', '35 | 50 | 50']   | 'expected: <50> but was: <40>'     |         |
        Expected the value of an input | ['Km | Fare?', '35 | 50']                | 'expected: <35> but was: <40>'     |         |
        Failed with a message only     | ['Km | Fare?', '35 | 50']                | No price list                      |         |
        """)
    void findsTheColumnOfAFailure(List<String> table, Throwable failure, Integer column, String valueTheCodeGave) {
        Optional<ComparedCell> found =
                cellsOf(parsed(table), failed(1, failure)).get(0);

        assertThat(found.map(ComparedCell::column).orElse(null)).isEqualTo(column);
        assertThat(found.map(ComparedCell::actualValue).orElse(null)).isEqualTo(valueTheCodeGave);
    }

    @DisplayName("Finds the cell of each case of a value set")
    @Description("""
        The row has one test case for each value of the set. A failed case expected the fare 50 and
        got 40.
        """)
    @TableTest("""
        Scenario           | Table                           | Failed Cases | Column Of Each Case?
        Second case failed | ['Km | Fare?', '{10, 35} | 50'] | [2]          | [none, 2]
        Both cases failed  | ['Km | Fare?', '{10, 35} | 50'] | [1, 2]       | [2, 2]
        """)
    void findsTheCellOfEachCaseOfAValueSet(
            List<String> table, List<Integer> failedCases, List<String> columnOfEachCase) {
        Throwable failure = new AssertionFailedError("expected: <50> but was: <40>", "50", "40");
        RowResult[] results = List.of(1, 2).stream()
                .map(position -> failedCases.contains(position)
                        ? failed(position, failure)
                        : new RowResult(position, true, null, "case"))
                .toArray(RowResult[]::new);

        assertThat(cellsOf(parsed(table), results).stream()
                        .map(found ->
                                found.map(cell -> String.valueOf(cell.column())).orElse("none"))
                        .toList())
                .isEqualTo(columnOfEachCase);
    }

    @Test
    @DisplayName("Reads a cell of one line as lines")
    void readsACellOfOneLineAsLines() {
        Table table = TableParser.parse("Km | Receipt?\n35 | Fare 50");
        Throwable failure =
                new AssertionFailedError("the receipt differs", "[\"Fare 50\"]", "[\"Fare 40\", \"Tip 5\"]");
        ComparedCells cells =
                new ComparedCells(table, rolesOf(table), new DeclaredColumnRoles(Map.of(1, List.of("lines"))));
        List<RowResult> results = List.of(failed(1, failure));

        assertThat(cells.foundFor(results, RowCases.byPosition(table, ExpandingColumns.NONE, results))
                        .get(0)
                        .comparedCell())
                .isEqualTo(new ComparedCell(2, List.of("Fare 40", "Tip 5")));
    }

    /** Reads the message of a failure. A message of JUnit states the two values that the failure holds. */
    @TypeConverter
    public static Throwable failure(String message) {
        Matcher compared = Pattern.compile("expected: <(.*)> but was: <(.*)>").matcher(message);
        return compared.matches()
                ? new AssertionFailedError(message, compared.group(1), compared.group(2))
                : new AssertionError(message);
    }

    /** The cell found for each result of a table whose first column expands a value set. */
    private static List<Optional<ComparedCell>> cellsOf(Table table, RowResult... results) {
        ComparedCells cells = new ComparedCells(table, rolesOf(table), DeclaredColumnRoles.NONE);
        RowCases cases = RowCases.byPosition(table, new ExpandingColumns(Set.of(0)), List.of(results));
        return cells.foundFor(List.of(results), cases).stream()
                .map(result -> Optional.ofNullable(result.comparedCell()))
                .toList();
    }

    private static ColumnRoles rolesOf(Table table) {
        return JunitColumnRoleExtractor.rolesOf(
                table, OptionalInt.empty(), table.columnCount(), JunitColumnRoleExtractor.DEFAULT_EXPECTATION_PATTERN);
    }

    private static Table parsed(List<String> lines) {
        return TableParser.parse(String.join("\n", lines));
    }

    private static RowResult failed(int position, Throwable failure) {
        return new RowResult(position, false, failure, "case");
    }
}
