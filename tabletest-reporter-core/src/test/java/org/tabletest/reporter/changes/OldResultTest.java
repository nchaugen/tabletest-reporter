package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Old results")
public class OldResultTest {

    @DisplayName("Tells what the old code gave for the inputs of a row")
    @Description("""
        The row now expects a fare of 50 for the age 35. One run of the old code is recorded, and its
        table has one row with an age and an expected fare.
        """)
    @TableTest("""
        Scenario                                  | Old Row  | Result Of The Old Row | Old Result?
        Old code gave the expected fare           | [35, 50] | passed                | same
        Old code gave another fare                | [35, 50] | expected 50, was 40   | 40
        Old row passed with another expected fare | [35, 40] | passed                | 40
        Old row failed, with the fare of now      | [35, 60] | expected 60, was 50   | same
        Old row failed, and with another fare     | [35, 60] | expected 60, was 40   | 40
        Failure states no values                  | [35, 50] | no fare for 35        | no fare for 35
        Old row did not run                       | [35, 50] | skipped               | not recorded
        Old row has another age                   | [36, 50] | passed                | not recorded
        """)
    void tellsWhatTheOldCodeGave(List<Object> oldRow, CaseOutcome resultOfTheOldRow, String oldResult) {
        List<String> columns = List.of("Age", "Fare?");
        RecordedTable old = RecordedTables.parse(columns, List.of(oldRow), List.of(resultOfTheOldRow.document()));

        assertThat(oldResultsOf(columns, List.of("35", "50"), old)).containsExactly(oldResult);
    }

    @DisplayName("Takes the first run that has a result for the inputs")
    @Description("""
        The row now expects a fare of 50 for the age 35. Each run is written as the ages it has with
        the fares that the code gave. The runs are in the order in which they were made.
        """)
    @TableTest("""
        Scenario                         | Runs                 | Old Result?
        No run at all                    | []                   | not recorded
        Row is in no run                 | [[7: 0], [36: 40]]   | not recorded
        Row is in the second run only    | [[7: 0], [35: 40]]   | 40
        Code changed between the runs    | [[35: 40], [35: 45]] | 40
        Code was right in the second run | [[35: 40], [35: 50]] | 40
        Code was wrong in the second run | [[35: 50], [35: 40]] | same
        """)
    void takesTheFirstRunWithAResult(List<Map<String, String>> runs, String oldResult) {
        List<String> columns = List.of("Age", "Fare?");
        RecordedTable[] tables = runs.stream()
                .map(run -> RecordedTables.passed(
                        columns,
                        run.entrySet().stream()
                                .map(fare -> List.<Object>of(fare.getKey(), fare.getValue()))
                                .toList()))
                .toArray(RecordedTable[]::new);

        assertThat(oldResultsOf(columns, List.of("35", "50"), tables)).containsExactly(oldResult);
    }

    @DisplayName("Names the expected column that a failure is about")
    @Description("""
        The table has an age and two expected values, a fare and a zone. The run has the same row,
        and an assertion of its test failed. A test stops at its first failure, so the other column
        is not known.
        """)
    @TableTest("""
        Scenario                            | Row          | Expected Value | Actual Value | Old Result?
        Failure expected the fare           | [35, 50, A]  | 50             | 40           | 'Fare? 40'
        Failure expected the zone           | [35, 50, A]  | A              | B            | 'Zone? B'
        Failure expected a value of neither | [35, 50, A]  | 35             | 7            | 'expected: <35> but was: <7>'
        Both columns have the value         | [35, 50, 50] | 50             | 40           | 'expected: <50> but was: <40>'
        """)
    void namesTheColumnOfAFailure(List<Object> row, String expectedValue, String actualValue, String oldResult) {
        List<String> columns = List.of("Age", "Fare?", "Zone?");
        RecordedTable old = RecordedTables.parse(
                columns, List.of(row), List.of(RecordedTables.failedCase(expectedValue, actualValue)));

        assertThat(oldResultsOf(columns, row, old)).containsExactly(oldResult);
    }

    @DisplayName("Uses an old run only when it has the same columns")
    @Description("""
        The table now has an age, a zone and the expected fare. The code gave a fare of 40 in the old
        run, with the zone A where that table has one.
        """)
    @TableTest("""
        Scenario                   | Old Columns               | Old Row        | Old Result?
        Same columns               | [Age, Zone, Fare?]        | [35, A, 40]    | 40
        Columns in another order   | [Zone, Age, Fare?]        | [A, 35, 40]    | 40
        Input renamed since        | [Years, Zone, Fare?]      | [35, A, 40]    | 40
        Input added since          | [Age, Fare?]              | [35, 40]       | not recorded
        Input taken out since      | [Age, Class, Zone, Fare?] | [35, 1, A, 40] | not recorded
        Expected value added since | [Age, Zone]               | [35, A]        | not recorded
        """)
    void usesARunWithTheSameColumns(List<String> oldColumns, List<Object> oldRow, String oldResult) {
        RecordedTable old = RecordedTables.passed(oldColumns, List.of(oldRow));

        assertThat(oldResultsOf(List.of("Age", "Zone", "Fare?"), List.of("35", "A", "50"), old))
                .containsExactly(oldResult);
    }

    @DisplayName("Finds the old result of each value in a value set")
    @Description("""
        The row now expects a fare of 50 for each of the ages 18, 35 and 66. The old run is written
        as its rows, each with its ages and the fare that the code gave.
        """)
    @TableTest("""
        Scenario                    | Old Rows                   | Old Results?
        One value gave another fare | [[{18, 35}, 50], [66, 25]] | [18: same, 35: same, 66: 25]
        Values in another order     | [[{66, 18}, 25], [35, 50]] | [18: 25, 35: same, 66: 25]
        One value is new            | [[{18, 35}, 50]]           | [18: same, 35: same, 66: not recorded]
        """)
    void findsTheOldResultOfEachValue(List<List<Object>> oldRows, Map<String, String> oldResults) {
        List<String> columns = List.of("Age", "Fare?");
        List<String> ages = List.of("18", "35", "66");
        List<Object> row = List.of(new LinkedHashSet<>(ages), "50");

        List<String> found = oldResultsOf(columns, row, RecordedTables.passed(columns, oldRows));

        assertThat(found).hasSize(ages.size());
        Map<String, String> byAge = new LinkedHashMap<>();
        IntStream.range(0, ages.size()).forEach(position -> byAge.put(ages.get(position), found.get(position)));
        assertThat(byAge).isEqualTo(oldResults);
    }

    @DisplayName("Knows a row without inputs by its scenario name")
    @TableTest("""
        Scenario              | Old Row     | Old Result?
        Row has the same name | [Adult, 40] | 40
        Row has another name  | [Child, 40] | not recorded
        """)
    void knowsARowWithoutInputsByItsName(List<Object> oldRow, String oldResult) {
        List<String> columns = List.of("Scenario", "Fare?");

        assertThat(oldResultsOf(columns, List.of("Adult", "50"), RecordedTables.passed(columns, List.of(oldRow))))
                .containsExactly(oldResult);
    }

    /** The result that a run recorded for a case, as the test tables write it. */
    record CaseOutcome(Map<String, Object> document) {}

    @TypeConverter
    public static CaseOutcome outcomeOf(String text) {
        if (text.startsWith("expected ")) {
            String[] values = text.substring("expected ".length()).split(", was ");
            return new CaseOutcome(RecordedTables.failedCase(values[0], values[1]));
        }
        return new CaseOutcome(
                switch (text) {
                    case "passed" -> RecordedTables.passedCase();
                    case "skipped" -> RecordedTables.skippedCase();
                    default -> RecordedTables.failedCase(text);
                });
    }

    private static List<String> oldResultsOf(List<String> columns, List<Object> row, RecordedTable... runs) {
        RecordedTable now = RecordedTables.passed(columns, List.of(row));
        return new OldCode(List.of(runs))
                .resultsFor(now, now.rows().get(0)).stream()
                        .map(result -> textOf(result, now.columns()))
                        .toList();
    }

    /** One expected column needs no name, as on the page. */
    private static String textOf(OldResult result, List<Column> columns) {
        boolean oneExpectation = columns.stream().filter(Column::isExpectation).count() == 1;
        return switch (result) {
            case OldResult.Same same -> "same";
            case OldResult.NotRecorded notRecorded -> "not recorded";
            case OldResult.Failed failed -> failed.message();
            case OldResult.Gave gave ->
                gave.values().entrySet().stream()
                        .map(value -> (oneExpectation
                                        ? ""
                                        : columns.get(value.getKey()).header() + " ")
                                + value.getValue())
                        .collect(Collectors.joining(", "));
        };
    }
}
