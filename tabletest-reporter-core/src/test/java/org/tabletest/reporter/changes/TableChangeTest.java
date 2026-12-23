package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Changed tables")
class TableChangeTest {

    @DisplayName("Finds the new and the removed tables of a run")
    @Description("""
        A table is written as its test class and its method. A class with no table in the run now did
        not run at all, as in a run of one test class.
        """)
    @TableTest("""
        Scenario                   | Tables Before                    | Tables Now                       | Changes?
        Same table                 | [FareTest.adult]                 | [FareTest.adult]                 | [FareTest.adult: UNCHANGED]
        Table added to a class     | [FareTest.adult]                 | [FareTest.adult, FareTest.child] | [FareTest.adult: UNCHANGED, FareTest.child: NEW]
        Table in a new class       | [FareTest.adult]                 | [FareTest.adult, ZoneTest.adult] | [FareTest.adult: UNCHANGED, ZoneTest.adult: NEW]
        Table taken out of a class | [FareTest.adult, FareTest.child] | [FareTest.adult]                 | [FareTest.adult: UNCHANGED, FareTest.child: REMOVED]
        Class did not run          | [FareTest.adult, ZoneTest.near]  | [FareTest.adult]                 | [FareTest.adult: UNCHANGED]
        Method renamed             | [FareTest.adult]                 | [FareTest.grownUp]               | [FareTest.grownUp: NEW, FareTest.adult: REMOVED]
        """)
    void findsNewAndRemovedTables(List<String> tablesBefore, List<String> tablesNow, Map<String, Change> changes) {
        assertThat(SpecChanges.between(tablesNamed(tablesBefore), tablesNamed(tablesNow), List.of()).stream()
                        .collect(Collectors.toMap(TableChangeTest::nameOf, TableChange::change)))
                .isEqualTo(changes);
    }

    @DisplayName("Counts a table as changed when a reader sees another table")
    @Description("""
        The table before has the title "Charges a fare", the columns Age and Fare?, and the rows
        [35, 50] and [7, 0].
        """)
    @TableTest("""
        Scenario              | Title Now      | Columns Now        | Rows Now                   | Change?
        Nothing edited        | Charges a fare | [Age, Fare?]       | [[35, 50], [7, 0]]         | UNCHANGED
        Rows in another order | Charges a fare | [Age, Fare?]       | [[7, 0], [35, 50]]         | UNCHANGED
        Title edited          | Charges by age | [Age, Fare?]       | [[35, 50], [7, 0]]         | CHANGED
        Header edited         | Charges a fare | [Years, Fare?]     | [[35, 50], [7, 0]]         | CHANGED
        Column added          | Charges a fare | [Age, Zone, Fare?] | [[35, A, 50], [7, A, 0]]   | CHANGED
        Column taken out      | Charges a fare | [Age]              | [[35], [7]]                | CHANGED
        Row edited            | Charges a fare | [Age, Fare?]       | [[35, 60], [7, 0]]         | CHANGED
        Row added             | Charges a fare | [Age, Fare?]       | [[35, 50], [7, 0], [1, 0]] | CHANGED
        Row taken out         | Charges a fare | [Age, Fare?]       | [[35, 50]]                 | CHANGED
        """)
    void countsATableAsChanged(String titleNow, List<String> columnsNow, List<List<Object>> rowsNow, Change change) {
        RecordedTable before =
                RecordedTables.passed(List.of("Age", "Fare?"), List.of(List.of("35", "50"), List.of("7", "0")));
        RecordedTable now = titled(titleNow, RecordedTables.passed(columnsNow, rowsNow));

        assertThat(SpecChanges.between(List.of(before), List.of(now), List.of()))
                .extracting(TableChange::change)
                .containsExactly(change);
    }

    private static List<RecordedTable> tablesNamed(List<String> names) {
        return names.stream().map(tableNamed()).toList();
    }

    private static Function<String, RecordedTable> tableNamed() {
        RecordedTable table = RecordedTables.passed(List.of("Age", "Fare?"), List.of(List.of("35", "50")));
        return name -> new RecordedTable(
                name.split("\\.")[0], name.split("\\.")[1], table.title(), table.columns(), table.rows());
    }

    private static String nameOf(TableChange change) {
        RecordedTable table = change.now().or(change::before).orElseThrow();
        return table.testClass() + "." + table.method();
    }

    private static RecordedTable titled(String title, RecordedTable table) {
        return new RecordedTable(table.testClass(), table.method(), title, table.columns(), table.rows());
    }
}
