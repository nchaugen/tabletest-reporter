package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;
import org.tabletest.reporter.junit.Lines;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Old results")
@Description("""
    Beside each expected value, the page shows what the code gave before the change. These rules say
    how it is found in the results of old test runs.
    """)
public class OldResultTest {

    @DisplayName("Finds what the old code gave for the same input")
    @TableTest("""
        Scenario                               | Old Table                 | Old Test Result                | Table Now                 | Old Fare?
        Passed with the same fare              | ['Km | Fare?', '35 | 50'] | passed                         | ['Km | Fare?', '35 | 50'] | same
        Passed with another fare               | ['Km | Fare?', '35 | 40'] | passed                         | ['Km | Fare?', '35 | 50'] | 40
        Failed with the same fare              | ['Km | Fare?', '35 | 50'] | gave 40 in column 2            | ['Km | Fare?', '35 | 50'] | 40
        Failed, and gave the fare expected now | ['Km | Fare?', '35 | 60'] | gave 50 in column 2            | ['Km | Fare?', '35 | 50'] | same
        Failed with a message only             | ['Km | Fare?', '35 | 50'] | No price list                  | ['Km | Fare?', '35 | 50'] | No price list
        Failed with two values and no column   | ['Km | Fare?', '35 | 50'] | 'expected: <50> but was: <40>' | ['Km | Fare?', '35 | 50'] | 'expected: <50> but was: <40>'
        Did not run                            | ['Km | Fare?', '35 | 50'] | skipped                        | ['Km | Fare?', '35 | 50'] | not recorded
        Had another input                      | ['Km | Fare?', '10 | 50'] | passed                         | ['Km | Fare?', '35 | 50'] | not recorded
        """)
    void findsWhatTheOldCodeGave(
            @Lines List<String> oldTable, TestResult oldTestResult, @Lines List<String> tableNow, String oldFare) {
        assertThat(oldResultsOf(tableNow, RecordedTables.withResults(oldTable, List.of(oldTestResult.document()))))
                .containsExactly(oldFare);
    }

    @DisplayName("Takes the earliest run that has the input")
    @Description("""
        Every row of the two old runs passed, with the fare that the code gave at that time.
        """)
    @TableTest("""
        Scenario                        | First Run                 | Second Run                | Table Now                 | Old Fare?
        Code changed between the runs   | ['Km | Fare?', '35 | 40'] | ['Km | Fare?', '35 | 45'] | ['Km | Fare?', '35 | 50'] | 40
        Code was right at first         | ['Km | Fare?', '35 | 50'] | ['Km | Fare?', '35 | 40'] | ['Km | Fare?', '35 | 50'] | same
        Row written after the first run | ['Km | Fare?', '10 | 20'] | ['Km | Fare?', '35 | 40'] | ['Km | Fare?', '35 | 50'] | 40
        Row is in no run                | ['Km | Fare?', '10 | 20'] | ['Km | Fare?', '10 | 20'] | ['Km | Fare?', '35 | 50'] | not recorded
        No run at all                   |                           |                           | ['Km | Fare?', '35 | 50'] | not recorded
        """)
    void takesTheEarliestRun(
            @Lines List<String> firstRun, @Lines List<String> secondRun, @Lines List<String> tableNow, String oldFare) {
        RecordedTable[] runs = Stream.of(firstRun, secondRun)
                .filter(Objects::nonNull)
                .map(RecordedTables::passed)
                .toArray(RecordedTable[]::new);

        assertThat(oldResultsOf(tableNow, runs)).containsExactly(oldFare);
    }

    @DisplayName("Takes the old result from the column that a failure names")
    @Description("""
        The test of the old table failed. The run says which column the failure is about, by the
        position of the column in the old table. A test stops at its first failure, so the old result
        of another expected column stays unknown.
        """)
    @TableTest("""
        Scenario                       | Old Table                                | Old Failure           | Table Now                                | Old Result?
        Names the fare                 | ['Km | Fare? | Zone?', '35 | 50 | East'] | gave 40 in column 2   | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'Fare? 40'
        Names the zone                 | ['Km | Fare? | Zone?', '35 | 50 | East'] | gave West in column 3 | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'Zone? West'
        Gave the fare expected now     | ['Km | Fare? | Zone?', '35 | 60 | East'] | gave 50 in column 2   | ['Km | Fare? | Zone?', '35 | 50 | East'] | not recorded
        Columns in another order now   | ['Km | Zone? | Fare?', '35 | East | 50'] | gave 40 in column 3   | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'Fare? 40'
        Names a column taken out since | ['Km | Fare? | Tip?', '35 | 50 | 5']     | gave 4 in column 3    | ['Km | Fare?', '35 | 50']                | gave 4 in column 3
        Names no column                | ['Km | Fare? | Zone?', '35 | 50 | East'] | No price list         | ['Km | Fare? | Zone?', '35 | 50 | East'] | No price list
        """)
    void takesTheOldResultFromTheColumnOfAFailure(
            @Lines List<String> oldTable, TestResult oldFailure, @Lines List<String> tableNow, String oldResult) {
        assertThat(oldResultsOf(tableNow, RecordedTables.withResults(oldTable, List.of(oldFailure.document()))))
                .containsExactly(oldResult);
    }

    @DisplayName("Uses an old table only when it has the same inputs")
    @Description("""
        The rows of the old table passed. With other inputs, the old test answered another question.
        """)
    @TableTest("""
        Scenario                    | Old Table                                          | Table Now                               | Old Fare?
        Same columns                | ['Km | Zone | Fare?', '35 | East | 40']            | ['Km | Zone | Fare?', '35 | East | 50'] | 40
        Columns in another order    | ['Zone | Km | Fare?', 'East | 35 | 40']            | ['Km | Zone | Fare?', '35 | East | 50'] | 40
        Input had another header    | ['Km | Area | Fare?', '35 | East | 40']            | ['Km | Zone | Fare?', '35 | East | 50'] | 40
        Input was not there         | ['Km | Fare?', '35 | 40']                          | ['Km | Zone | Fare?', '35 | East | 50'] | not recorded
        Input taken out since       | ['Km | Zone | Time | Fare?', '35 | East | 9 | 40'] | ['Km | Zone | Fare?', '35 | East | 50'] | not recorded
        Expected fare was not there | ['Km | Zone', '35 | East']                         | ['Km | Zone | Fare?', '35 | East | 50'] | not recorded
        """)
    void usesAnOldTableWithTheSameInputs(@Lines List<String> oldTable, @Lines List<String> tableNow, String oldFare) {
        assertThat(oldResultsOf(tableNow, RecordedTables.passed(oldTable))).containsExactly(oldFare);
    }

    @DisplayName("Finds the old result of each value in a value set")
    @Description("""
        The rows of the old table passed.
        """)
    @TableTest("""
        Scenario                    | Old Table                                  | Table Now                           | Old Fare For Each Km?
        One value gave another fare | ['Km | Fare?', '{10, 35} | 50', '60 | 90'] | ['Km | Fare?', '{10, 35, 60} | 50'] | ['10: same', '35: same', '60: 90']
        One value is new            | ['Km | Fare?', '{10, 35} | 50']            | ['Km | Fare?', '{10, 35, 60} | 50'] | ['10: same', '35: same', '60: not recorded']
        Values in another order     | ['Km | Fare?', '{60, 35, 10} | 50']        | ['Km | Fare?', '{10, 35, 60} | 50'] | ['10: same', '35: same', '60: same']
        """)
    void findsTheOldResultOfEachValue(
            @Lines List<String> oldTable, @Lines List<String> tableNow, @Lines List<String> oldFareForEachKm) {
        List<RecordedCase> cases = RecordedTables.passed(tableNow).rows().get(0).cases();
        List<String> found = oldResultsOf(tableNow, RecordedTables.passed(oldTable));

        assertThat(IntStream.range(0, found.size())
                        .mapToObj(position -> cases.get(position).values().get(0) + ": " + found.get(position))
                        .toList())
                .isEqualTo(oldFareForEachKm);
    }

    @DisplayName("Says which values gave another result")
    @Description("""
        The page has one cell for the old results of a row. A value that gave another fare is red in its
        value set, so the cell names it only where the red values do not tell enough.
        """)
    @TableTest("""
        Scenario                        | Old Table                                                               | Table Now                                       | Old Fares?
        Every value gave the same       | ['Km | Fare?', '{10, 35} | 50']                                         | ['Km | Fare?', '{10, 35} | 50']                 | same
        Every value gave one other fare | ['Km | Fare?', '{10, 35} | 40']                                         | ['Km | Fare?', '{10, 35} | 50']                 | 40
        One value gave another fare     | ['Km | Fare?', '10 | 50', '35 | 40']                                    | ['Km | Fare?', '{10, 35} | 50']                 | 40
        Values gave two other fares     | ['Km | Fare?', '10 | 30', '35 | 40']                                    | ['Km | Fare?', '{10, 35} | 50']                 | ['30 for 10', '40 for 35']
        One value is new                | ['Km | Fare?', '10 | 50']                                               | ['Km | Fare?', '{10, 35} | 50']                 | not recorded for 35
        Two value sets                  | ['Km | Zone | Fare?', '10 | {A, B} | 50', '35 | A | 50', '35 | B | 40'] | ['Km | Zone | Fare?', '{10, 35} | {A, B} | 50'] | 40 for 35 and B
        """)
    void saysWhichValuesGaveAnotherResult(
            @Lines List<String> oldTable, @Lines List<String> tableNow, @Lines List<String> oldFares) {
        RecordedTable now = RecordedTables.passed(tableNow);
        RecordedRow row = now.rows().get(0);
        List<OldResult> results = new OldCode(List.of(RecordedTables.passed(oldTable))).resultsFor(now, row);

        assertThat(OldResultNotes.of(row, results).notes().stream()
                        .map(note -> textOf(note.result(), now.columns())
                                + (note.cases() == null ? "" : " for " + note.cases()))
                        .toList())
                .isEqualTo(oldFares);
    }

    @DisplayName("Finds a row without inputs by its name")
    @Description("""
        The column Trip has the scenario names. The rows of the old table passed.
        """)
    @TableTest("""
        Scenario     | Old Table                     | Table Now                     | Old Fare?
        Same name    | ['Trip | Fare?', 'Town | 40'] | ['Trip | Fare?', 'Town | 50'] | 40
        Another name | ['Trip | Fare?', 'Park | 40'] | ['Trip | Fare?', 'Town | 50'] | not recorded
        """)
    void findsARowWithoutInputsByItsName(@Lines List<String> oldTable, @Lines List<String> tableNow, String oldFare) {
        assertThat(oldResultsOf(tableNow, RecordedTables.passed(oldTable))).containsExactly(oldFare);
    }

    /** The result that a run recorded for a test case. */
    record TestResult(Map<String, Object> document) {}

    /**
     * Reads {@code passed}, {@code skipped} or a failure. A failure names its cell, as in
     * {@code gave 40 in column 2}, or it is a message. A message of JUnit also has the texts of the
     * two values that it compared.
     */
    @TypeConverter
    public static TestResult testResult(String text) {
        Matcher gave = Pattern.compile("gave (.*) in column (\\d+)").matcher(text);
        if (gave.matches()) {
            Map<String, Object> failed =
                    new LinkedHashMap<>(RecordedTables.failedCase(Integer.parseInt(gave.group(2)), gave.group(1)));
            failed.put("errorMessage", text);
            return new TestResult(failed);
        }
        Matcher compared = Pattern.compile("expected: <(.*)> but was: <(.*)>").matcher(text);
        if (compared.matches()) {
            return new TestResult(RecordedTables.failedCase(compared.group(1), compared.group(2)));
        }
        return new TestResult(
                switch (text) {
                    case "passed" -> RecordedTables.passedCase();
                    case "skipped" -> RecordedTables.skippedCase();
                    default -> RecordedTables.failedCase(text);
                });
    }

    private static List<String> oldResultsOf(List<String> tableNow, RecordedTable... runs) {
        RecordedTable now = RecordedTables.passed(tableNow);
        return new OldCode(List.of(runs))
                .resultsFor(now, now.rows().get(0)).stream()
                        .map(result -> textOf(result, now.columns()))
                        .toList();
    }

    /** Only one of several expected columns needs its name. */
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
