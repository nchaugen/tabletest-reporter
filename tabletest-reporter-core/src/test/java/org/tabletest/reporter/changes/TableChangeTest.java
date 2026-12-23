package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverterSources;
import org.tabletest.reporter.junit.Lines;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Changed tables")
@TypeConverterSources(OldResultTest.class)
class TableChangeTest {

    @DisplayName("Marks each table as new or removed")
    @Description("""
        A table is known by its test class and its method.
        """)
    @TableTest("""
        Scenario           | Run Before                                          | Run Now                                                              | Marked Tables?
        Nothing edited     | ['FareTest.town', 'FareTest.park', 'ZoneTest.east'] | ['FareTest.town', 'FareTest.park', 'ZoneTest.east']                  | ['FareTest.town unchanged', 'FareTest.park unchanged', 'ZoneTest.east unchanged']
        Table added        | ['FareTest.town', 'FareTest.park', 'ZoneTest.east'] | ['FareTest.town', 'FareTest.park', 'FareTest.port', 'ZoneTest.east'] | ['FareTest.town unchanged', 'FareTest.park unchanged', 'FareTest.port new', 'ZoneTest.east unchanged']
        Table deleted      | ['FareTest.town', 'FareTest.park', 'ZoneTest.east'] | ['FareTest.town', 'ZoneTest.east']                                   | ['FareTest.town unchanged', 'ZoneTest.east unchanged', 'FareTest.park removed']
        Method renamed     | ['FareTest.town', 'FareTest.park', 'ZoneTest.east'] | ['FareTest.city', 'FareTest.park', 'ZoneTest.east']                  | ['FareTest.city new', 'FareTest.park unchanged', 'ZoneTest.east unchanged', 'FareTest.town removed']
        Only one class ran | ['FareTest.town', 'FareTest.park', 'ZoneTest.east'] | ['FareTest.town', 'FareTest.park']                                   | ['FareTest.town unchanged', 'FareTest.park unchanged']
        """)
    void marksEachTable(@Lines List<String> runBefore, @Lines List<String> runNow, @Lines List<String> markedTables) {
        List<RecordedTable> before = tablesNamed(runBefore);

        assertThat(SpecChanges.between(before, tablesNamed(runNow), List.of()).stream()
                        .map(TableChangeTest::markedTable)
                        .toList())
                .isEqualTo(markedTables);
    }

    @DisplayName("Marks a table as changed when any part of it is edited")
    @TableTest("""
        Scenario              | Title Before   | Table Before                         | Title Now         | Table Now                                                 | Mark?
        Nothing edited        | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Km | Fare?', '35 | 50', '10 | 20']                      | unchanged
        Rows in another order | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Km | Fare?', '10 | 20', '35 | 50']                      | unchanged
        Title edited          | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges by length | ['Km | Fare?', '35 | 50', '10 | 20']                      | changed
        Header edited         | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Mi | Fare?', '35 | 50', '10 | 20']                      | changed
        Column added          | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Km | Zone | Fare?', '35 | East | 50', '10 | East | 20'] | changed
        Column taken out      | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Km', '35', '10']                                        | changed
        Row edited            | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Km | Fare?', '35 | 60', '10 | 20']                      | changed
        Row added             | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Km | Fare?', '35 | 50', '10 | 20', '60 | 90']           | changed
        Row deleted           | Charges a fare | ['Km | Fare?', '35 | 50', '10 | 20'] | Charges a fare    | ['Km | Fare?', '35 | 50']                                 | changed
        """)
    void marksAnEditedTable(
            String titleBefore,
            @Lines List<String> tableBefore,
            String titleNow,
            @Lines List<String> tableNow,
            String mark) {
        RecordedTable before = titled(titleBefore, RecordedTables.passed(tableBefore));
        RecordedTable now = titled(titleNow, RecordedTables.passed(tableNow));

        assertThat(SpecChanges.between(List.of(before), List.of(now), List.of()))
                .extracting(TableChangeTest::markOf)
                .containsExactly(mark);
    }

    @DisplayName("Shows a row that was edited or has another outcome")
    @Description("""
        The page folds a row that says nothing new. A row can be the same and still be news, because the
        code changed under it.
        """)
    @TableTest("""
        Scenario                   | Table Before              | Result Before                  | Table Now                 | Result Now                     | Row?
        Nothing changed            | ['Km | Fare?', '35 | 50'] | passed                         | ['Km | Fare?', '35 | 50'] | passed                         | folded
        Row edited                 | ['Km | Fare?', '35 | 40'] | passed                         | ['Km | Fare?', '35 | 50'] | passed                         | shown
        Code fixed, same row       | ['Km | Fare?', '35 | 50'] | 'expected: <50> but was: <40>' | ['Km | Fare?', '35 | 50'] | passed                         | shown
        Code broken, same row      | ['Km | Fare?', '35 | 50'] | passed                         | ['Km | Fare?', '35 | 50'] | 'expected: <50> but was: <40>' | shown
        Fails now as it did before | ['Km | Fare?', '35 | 50'] | 'expected: <50> but was: <40>' | ['Km | Fare?', '35 | 50'] | 'expected: <50> but was: <40>' | folded
        Did not run before         | ['Km | Fare?', '35 | 50'] | skipped                        | ['Km | Fare?', '35 | 50'] | passed                         | folded
        Does not run now           | ['Km | Fare?', '35 | 50'] | passed                         | ['Km | Fare?', '35 | 50'] | skipped                        | folded
        """)
    void showsARowThatIsNews(
            @Lines List<String> tableBefore,
            OldResultTest.TestResult resultBefore,
            @Lines List<String> tableNow,
            OldResultTest.TestResult resultNow,
            String row) {
        TableChange change = TableChange.between(
                Optional.of(RecordedTables.withResults(tableBefore, List.of(resultBefore.document()))),
                Optional.of(RecordedTables.withResults(tableNow, List.of(resultNow.document()))),
                List.of());

        assertThat(change.rows())
                .extracting(compared -> compared.isNews() ? "shown" : "folded")
                .containsExactly(row);
    }

    private static List<RecordedTable> tablesNamed(List<String> names) {
        return names.stream().map(TableChangeTest::tableNamed).toList();
    }

    private static RecordedTable tableNamed(String name) {
        RecordedTable table = RecordedTables.passed(List.of("Km | Fare?", "35 | 50"));
        String[] classAndMethod = name.split("\\.");
        return new RecordedTable(
                new TableId(classAndMethod[0], classAndMethod[1], null),
                table.title(),
                table.description(),
                table.columns(),
                table.rows());
    }

    private static String markedTable(TableChange change) {
        RecordedTable table = change.now().or(change::before).orElseThrow();
        return table.id().testClass() + "." + table.id().method() + " " + markOf(change);
    }

    private static String markOf(TableChange change) {
        return change.change().name().toLowerCase(Locale.ROOT);
    }

    private static RecordedTable titled(String title, RecordedTable table) {
        return new RecordedTable(table.id(), title, table.description(), table.columns(), table.rows());
    }
}
