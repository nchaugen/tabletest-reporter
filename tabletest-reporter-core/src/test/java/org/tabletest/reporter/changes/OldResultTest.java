package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;
import org.tabletest.reporter.junit.Lines;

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
        Failed with the same fare              | ['Km | Fare?', '35 | 50'] | 'expected: <50> but was: <40>' | ['Km | Fare?', '35 | 50'] | 40
        Failed, and gave the fare expected now | ['Km | Fare?', '35 | 60'] | 'expected: <60> but was: <50>' | ['Km | Fare?', '35 | 50'] | same
        Failed with a message only             | ['Km | Fare?', '35 | 50'] | No price list                  | ['Km | Fare?', '35 | 50'] | No price list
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

    @DisplayName("Finds the expected column that a failure is about")
    @Description("""
        The table has two expected values, and its test failed in the old run. A failure does not
        name a column, so the value that it expected must tell. A test stops at its first failure, so
        the old result of the other column stays unknown.
        """)
    @TableTest("""
        Scenario                    | Table                                    | Failure                            | Old Result?
        Expected the fare           | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'expected: <50> but was: <40>'     | 'Fare? 40'
        Expected the zone           | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'expected: <East> but was: <West>' | 'Zone? West'
        Expected a value of neither | ['Km | Fare? | Zone?', '35 | 50 | East'] | 'expected: <3> but was: <2>'       | 'expected: <3> but was: <2>'
        Both columns have the value | ['Km | Fare? | Zone?', '35 | 50 | 50']   | 'expected: <50> but was: <40>'     | 'expected: <50> but was: <40>'
        """)
    void findsTheColumnOfAFailure(@Lines List<String> table, TestResult failure, String oldResult) {
        assertThat(oldResultsOf(table, RecordedTables.withResults(table, List.of(failure.document()))))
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

    /** Reads {@code passed}, {@code skipped} or the message of a failure. */
    @TypeConverter
    public static TestResult testResult(String text) {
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
