package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Changed columns")
class ColumnPairsTest {

    @DisplayName("Finds each column in the table before")
    @Description("""
        A column that is not in the result is new. A header that ends with a question mark is an
        expected value.
        """)
    @TableTest("""
        Scenario                            | Columns Before     | Columns Now          | Found As?
        Same columns                        | [Age, Zone, Fare?] | [Age, Zone, Fare?]   | [Age: Age, Zone: Zone, Fare?: Fare?]
        Columns in another order            | [Age, Zone, Fare?] | [Zone, Age, Fare?]   | [Zone: Zone, Age: Age, Fare?: Fare?]
        Column added                        | [Age, Fare?]       | [Age, Zone, Fare?]   | [Age: Age, Fare?: Fare?]
        Column taken out                    | [Age, Zone, Fare?] | [Age, Fare?]         | [Age: Age, Fare?: Fare?]
        Column renamed in its place         | [Age, Zone, Fare?] | [Years, Zone, Fare?] | [Years: Age, Zone: Zone, Fare?: Fare?]
        Column renamed and another added    | [Age, Fare?]       | [Years, Zone, Fare?] | [Fare?: Fare?]
        Input replaced by an expected value | [Age, Zone, Fare?] | [Age, Zone?, Fare?]  | [Age: Age, Fare?: Fare?]
        """)
    void findsEachColumnInTheTableBefore(
            List<String> columnsBefore, List<String> columnsNow, Map<String, String> foundAs) {
        List<Column> before = RecordedTables.passed(columnsBefore, List.of()).columns();
        List<Column> now = RecordedTables.passed(columnsNow, List.of()).columns();

        Map<String, String> found = new LinkedHashMap<>();
        IntStream.range(0, now.size())
                .forEach(position -> ColumnPairs.of(before, now)
                        .get(position)
                        .ifPresent(old -> found.put(
                                now.get(position).header(), before.get(old).header())));
        assertThat(found).isEqualTo(foundAs);
    }
}
