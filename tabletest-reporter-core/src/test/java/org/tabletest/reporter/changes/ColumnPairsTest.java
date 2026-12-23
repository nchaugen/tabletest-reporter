package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Changed columns")
class ColumnPairsTest {

    @DisplayName("Tells a renamed column from a new one")
    @Description("""
        The reporter needs to know the columns before it can compare the rows of two tables.
        """)
    @TableTest("""
        Scenario                            | Table Before                            | Table Now                                          | Columns Now?
        Nothing edited                      | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Zone | Fare?', '35 | East | 50']            | 'Km | Zone | Fare?'
        Columns in another order            | ['Km | Zone | Fare?', '35 | East | 50'] | ['Zone | Km | Fare?', 'East | 35 | 50']            | 'Zone | Km | Fare?'
        Header edited                       | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Area | Fare?', '35 | East | 50']            | 'Km | Area (was Zone) | Fare?'
        Column added                        | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Zone | Time | Fare?', '35 | East | 9 | 50'] | 'Km | Zone | Time (new) | Fare?'
        Column taken out                    | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Fare?', '35 | 50']                          | 'Km | Fare?'
        Header edited and a column added    | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Area | Time | Fare?', '35 | East | 9 | 50'] | 'Km | Area (new) | Time (new) | Fare?'
        Input replaced by an expected value | ['Km | Zone | Fare?', '35 | East | 50'] | ['Km | Area? | Fare?', '35 | East | 50']           | 'Km | Area? (new) | Fare?'
        """)
    void tellsARenamedColumnFromANewOne(
            @Lines List<String> tableBefore, @Lines List<String> tableNow, @Lines String columnsNow) {
        List<Column> before = RecordedTables.passed(tableBefore).columns();
        List<Column> now = RecordedTables.passed(tableNow).columns();
        List<OptionalInt> sources = ColumnPairs.of(before, now);

        assertThat(IntStream.range(0, now.size())
                        .mapToObj(position ->
                                now.get(position).header() + noteOn(now.get(position), before, sources.get(position)))
                        .collect(Collectors.joining(" | ")))
                .isEqualTo(columnsNow);
    }

    private static String noteOn(Column column, List<Column> before, OptionalInt source) {
        if (source.isEmpty()) {
            return " (new)";
        }
        String oldHeader = before.get(source.getAsInt()).header();
        return oldHeader.equals(column.header()) ? "" : " (was " + oldHeader + ")";
    }
}
