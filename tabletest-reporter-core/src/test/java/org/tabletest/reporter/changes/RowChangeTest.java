package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Changed rows")
@Description("""
    A person edits a table between two runs. These rules say which row of the table now is which row
    of the table before. The result shows each row with its mark.
    """)
class RowChangeTest {

    @DisplayName("Marks each row as new, changed or removed")
    @Description("""
        The column Trip has the scenario names.
        """)
    @TableTest("""
        Scenario                            | Table Before                                              | Table Now                                                                   | Marked Rows?
        Nothing edited                      | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20']                   | ['Town | 35 | 50 | unchanged', 'Park | 10 | 20 | unchanged']
        Rows in another order               | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Park | 10 | 20', 'Town | 35 | 50']                   | ['Park | 10 | 20 | unchanged', 'Town | 35 | 50 | unchanged']
        Row added                           | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Port | 60 | 90', 'Park | 10 | 20'] | ['Town | 35 | 50 | unchanged', 'Port | 60 | 90 | new', 'Park | 10 | 20 | unchanged']
        Row deleted                         | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Town | 35 | 50']                                     | ['Town | 35 | 50 | unchanged', 'Park | 10 | 20 | removed']
        Expected value edited               | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Town | 35 | 60', 'Park | 10 | 20']                   | ['Town | 35 | 60 | changed', 'Park | 10 | 20 | unchanged']
        Input edited                        | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Town | 40 | 50', 'Park | 10 | 20']                   | ['Town | 40 | 50 | changed', 'Park | 10 | 20 | unchanged']
        Name edited                         | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'City | 35 | 50', 'Park | 10 | 20']                   | ['City | 35 | 50 | changed', 'Park | 10 | 20 | unchanged']
        Name and expected value edited      | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'City | 35 | 60', 'Park | 10 | 20']                   | ['City | 35 | 60 | changed', 'Park | 10 | 20 | unchanged']
        Name and input edited               | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'City | 40 | 50', 'Park | 10 | 20']                   | ['City | 40 | 50 | new', 'Park | 10 | 20 | unchanged', 'Town | 35 | 50 | removed']
        Row copied under another name       | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Town | 35 | 50', 'City | 35 | 50', 'Park | 10 | 20'] | ['Town | 35 | 50 | unchanged', 'City | 35 | 50 | new', 'Park | 10 | 20 | unchanged']
        Name of one row, input of the other | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Park | 10 | 20'] | ['Trip | Km | Fare?', 'Town | 10 | 20']                                     | ['Town | 10 | 20 | changed', 'Park | 10 | 20 | removed']
        """)
    void marksEachRow(@Lines List<String> tableBefore, @Lines List<String> tableNow, @Lines List<String> markedRows) {
        assertThat(markedRowsBetween(tableBefore, tableNow)).isEqualTo(markedRows);
    }

    @DisplayName("Tells two rows with the same name apart")
    @TableTest("""
        Scenario          | Table Before                                              | Table Now                                                 | Marked Rows?
        First row edited  | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Town | 40 | 60'] | ['Trip | Km | Fare?', 'Town | 36 | 50', 'Town | 40 | 60'] | ['Town | 36 | 50 | changed', 'Town | 40 | 60 | unchanged']
        First row deleted | ['Trip | Km | Fare?', 'Town | 35 | 50', 'Town | 40 | 60'] | ['Trip | Km | Fare?', 'Town | 40 | 60']                   | ['Town | 40 | 60 | unchanged', 'Town | 35 | 50 | removed']
        """)
    void tellsRowsWithTheSameNameApart(
            @Lines List<String> tableBefore, @Lines List<String> tableNow, @Lines List<String> markedRows) {
        assertThat(markedRowsBetween(tableBefore, tableNow)).isEqualTo(markedRows);
    }

    @DisplayName("Knows a row without a name by its inputs")
    @Description("""
        The tables have two inputs, and no scenario column.
        """)
    @TableTest("""
        Scenario              | Table Before                            | Table Now                               | Marked Rows?
        Expected value edited | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Zone | Fare?', '35 | East | 60'] | '35 | East | 60 | changed'
        One input edited      | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Zone | Fare?', '35 | West | 50'] | ['35 | West | 50 | new', '35 | East | 50 | removed']
        """)
    void knowsARowWithoutANameByItsInputs(
            @Lines List<String> tableBefore, @Lines List<String> tableNow, @Lines List<String> markedRows) {
        assertThat(markedRowsBetween(tableBefore, tableNow)).isEqualTo(markedRows);
    }

    @DisplayName("Knows a renamed row by its value set")
    @Description("""
        The name of the row changes in each scenario, so only the distances can tell that it is the
        same row.
        """)
    @TableTest("""
        Scenario            | Table Before                                  | Table Now                                         | Marked Rows?
        Same values         | ['Trip | Km | Fare?', 'Town | {35, 40} | 50'] | ['Trip | Km | Fare?', 'City | {40, 35} | 50']     | 'City | {40, 35} | 50 | changed'
        Value added         | ['Trip | Km | Fare?', 'Town | {35, 40} | 50'] | ['Trip | Km | Fare?', 'City | {35, 40, 45} | 50'] | 'City | {35, 40, 45} | 50 | changed'
        Only one value left | ['Trip | Km | Fare?', 'Town | {35, 40} | 50'] | ['Trip | Km | Fare?', 'City | 35 | 50']           | 'City | 35 | 50 | changed'
        One value replaced  | ['Trip | Km | Fare?', 'Town | {35, 40} | 50'] | ['Trip | Km | Fare?', 'City | {35, 45} | 50']     | ['City | {35, 45} | 50 | new', 'Town | {35, 40} | 50 | removed']
        """)
    void knowsARenamedRowByItsValueSet(
            @Lines List<String> tableBefore, @Lines List<String> tableNow, @Lines List<String> markedRows) {
        assertThat(markedRowsBetween(tableBefore, tableNow)).isEqualTo(markedRows);
    }

    private static List<String> markedRowsBetween(List<String> before, List<String> now) {
        return RowPairing.of(RecordedTables.passed(before), RecordedTables.passed(now)).stream()
                .map(RowChangeTest::markedRow)
                .toList();
    }

    private static String markedRow(RowChange row) {
        String cells = row.now().or(row::before).orElseThrow().cells().stream()
                .map(RecordedTables::written)
                .collect(Collectors.joining(" | "));
        return cells + " | " + row.change().name().toLowerCase(Locale.ROOT);
    }
}
