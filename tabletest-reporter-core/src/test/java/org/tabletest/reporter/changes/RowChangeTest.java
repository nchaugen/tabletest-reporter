package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Changed rows")
class RowChangeTest {

    private static final List<String> COLUMNS = List.of("Scenario", "Age", "Fare?");

    @DisplayName("Tells how a row changed since the run before")
    @Description("""
        A row has a scenario name, an age and the expected fare. Each run has at most one row. Two
        changes mean that the two rows have nothing to do with each other.
        """)
    @TableTest("""
        Scenario                         | Row Before      | Row Now            | Change?
        Nothing edited                   | [Adult, 35, 50] | [Adult, 35, 50]    | [UNCHANGED]
        Input edited                     | [Adult, 35, 50] | [Adult, 40, 50]    | [CHANGED]
        Expected value edited            | [Adult, 35, 50] | [Adult, 35, 60]    | [CHANGED]
        Every value edited, name kept    | [Adult, 35, 50] | [Adult, 40, 60]    | [CHANGED]
        Name edited                      | [Adult, 35, 50] | [Grown-up, 35, 50] | [CHANGED]
        Name and expected value edited   | [Adult, 35, 50] | [Grown-up, 35, 60] | [CHANGED]
        Name and input edited            | [Adult, 35, 50] | [Child, 7, 50]     | [NEW, REMOVED]
        Row written since the run before |                 | [Adult, 35, 50]    | [NEW]
        Row deleted since the run before | [Adult, 35, 50] |                    | [REMOVED]
        """)
    void tellsHowARowChanged(List<Object> rowBefore, List<Object> rowNow, List<Change> changes) {
        assertThat(changesBetween(COLUMNS, rowBefore, rowNow)).isEqualTo(changes);
    }

    @DisplayName("Knows a row without a scenario name by its inputs")
    @Description("The table has an age, a zone and the expected fare, and no scenario column.")
    @TableTest("""
        Scenario              | Row Before  | Row Now     | Change?
        Expected value edited | [35, A, 50] | [35, A, 60] | [CHANGED]
        One input edited      | [35, A, 50] | [40, A, 50] | [NEW, REMOVED]
        """)
    void knowsARowWithoutANameByItsInputs(List<Object> rowBefore, List<Object> rowNow, List<Change> changes) {
        assertThat(changesBetween(List.of("Age", "Zone", "Fare?"), rowBefore, rowNow))
                .isEqualTo(changes);
    }

    @DisplayName("Knows a renamed row by its value set")
    @Description("""
        The scenario name of the row changed, so only the ages can tell that it is the same row. The
        order of the values in a set has no meaning.
        """)
    @TableTest("""
        Scenario                 | Ages Before  | Ages Now     | Change?
        Same values, other order | {18, 35}     | {35, 18}     | [CHANGED]
        Value added              | {18, 35}     | {18, 35, 66} | [CHANGED]
        Value taken out          | {18, 35, 66} | {18, 35}     | [CHANGED]
        One value became a set   | 35           | {18, 35}     | [CHANGED]
        One value replaced       | {18, 35}     | {18, 66}     | [NEW, REMOVED]
        """)
    void knowsARenamedRowByItsValueSet(Object agesBefore, Object agesNow, List<Change> changes) {
        assertThat(changesBetween(COLUMNS, List.of("Adult", agesBefore, "50"), List.of("Grown-up", agesNow, "50")))
                .isEqualTo(changes);
    }

    @DisplayName("Pairs each row with one row of the run before")
    @Description("""
        A pair has the position of the row now and of the row before, from 1. The rows have a scenario
        name, an age and the expected fare.
        """)
    @TableTest("""
        Scenario                           | Rows Before                        | Rows Now                                       | Pairs?
        Rows in another order              | [[Adult, 35, 50], [Child, 7, 0]]   | [[Child, 7, 0], [Adult, 35, 50]]               | [1: 2, 2: 1]
        Row written above the others       | [[Adult, 35, 50], [Child, 7, 0]]   | [[Baby, 1, 0], [Adult, 35, 50], [Child, 7, 0]] | [2: 1, 3: 2]
        Name of one row, inputs of another | [[Adult, 35, 50], [Child, 7, 0]]   | [[Adult, 7, 0]]                                | [1: 1]
        One name twice, one of them edited | [[Adult, 35, 50], [Adult, 40, 50]] | [[Adult, 40, 50], [Adult, 36, 50]]             | [1: 2, 2: 1]
        Copy of a row under another name   | [[Adult, 35, 50]]                  | [[Adult, 35, 50], [Grown-up, 35, 50]]          | [1: 1]
        """)
    void pairsEachRowWithOneRowBefore(
            List<List<Object>> rowsBefore, List<List<Object>> rowsNow, Map<String, Integer> pairs) {
        RecordedTable before = RecordedTables.passed(COLUMNS, rowsBefore);
        RecordedTable now = RecordedTables.passed(COLUMNS, rowsNow);

        Map<String, Integer> paired = new TreeMap<>();
        RowPairing.of(before, now).stream()
                .filter(row -> row.before().isPresent() && row.now().isPresent())
                .forEach(row -> paired.put(
                        String.valueOf(positionOf(row.now().get(), now)),
                        positionOf(row.before().get(), before)));
        assertThat(paired).isEqualTo(pairs);
    }

    private static List<Change> changesBetween(List<String> columns, List<Object> rowBefore, List<Object> rowNow) {
        return RowPairing.of(tableOf(columns, rowBefore), tableOf(columns, rowNow)).stream()
                .map(RowChange::change)
                .toList();
    }

    private static RecordedTable tableOf(List<String> columns, List<Object> row) {
        return RecordedTables.passed(columns, row == null ? List.of() : List.of(row));
    }

    private static int positionOf(RecordedRow row, RecordedTable table) {
        return 1
                + IntStream.range(0, table.rows().size())
                        .filter(position -> table.rows().get(position).cells().equals(row.cells()))
                        .findFirst()
                        .orElseThrow();
    }
}
