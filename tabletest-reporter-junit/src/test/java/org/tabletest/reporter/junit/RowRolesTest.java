package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.parser.Table;
import org.tabletest.parser.TableParser;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class RowRolesTest {

    private static final Table TABLE = TableParser.parse("""
        Year
        {2004, 2008}
        2001
        """);

    @DisplayName("Marks a row by the results of all its cases")
    @Description("""
        The table has two rows and no scenario column. The first row has a value set of two values,
        so it runs as cases 1 and 2. The second row runs as case 3. The position of a case in the
        run names its row, so the mark does not depend on the name that JUnit shows for the case.
        """)
    @TableTest("""
        Scenario                            | Cases With A Result | Failed Cases       | Role Of Each Row?
        Every case passed                   | [1, 2, 3]           | []                 | [{passed}, {passed}]
        A case of the value set failed      | [1, 2, 3]           | {[1], [2], [1, 2]} | [{failed}, {passed}]
        The case of the second row failed   | [1, 2, 3]           | [3]                | [{passed}, {failed}]
        A case of the value set did not run | {[1, 3], [2, 3]}    | []                 | [{}, {passed}]
        Only a failed case ran              | [1]                 | [1]                | [{failed}, {}]
        No case ran                         | []                  | []                 | [{}, {}]
        """)
    void marksARowByItsCases(
            List<Integer> casesWithAResult, List<Integer> failedCases, List<Set<String>> roleOfEachRow) {
        List<RowResult> results = casesWithAResult.stream()
                .map(position -> new RowResult(position, !failedCases.contains(position), null, "Case " + position))
                .toList();

        RowRoles rowRoles = new RowRoles(TABLE, results, new ExpandingColumns(Set.of(0)));

        assertThat(IntStream.range(0, TABLE.rows().size())
                        .mapToObj(rowRoles::roleFor)
                        .map(RowRolesTest::tokensOf)
                        .toList())
                .isEqualTo(roleOfEachRow);
    }

    @DisplayName("Marks a row by the cases that state it")
    @Description("""
        From `tabletest-junit` 1.4.0 the runner states the data row of each test case, and how many
        cases that row gives. The table has three rows: `{1, 2}`, `{0xF, 15}` and `4`. Its second
        row holds one number in two spellings, so the table runs four cases and shows five. A case
        with no stated row comes from another source of test cases.
        """)
    @TableTest("""
        Scenario                           | Cases With A Result | Row Of Each Case         | Cases Of Each Row | Failed Cases | Role Of Each Row?
        Runner states no row               | [1, 2, 3, 4]        | [:]                      | []                | [4]          | [{}, {}, {}]
        Each case states its row           | [1, 2, 3, 4]        | [1: 1, 2: 1, 3: 2, 4: 3] | [2, 1, 1]         | [4]          | [{passed}, {passed}, {failed}]
        One case of two failed             | [1, 2, 3, 4]        | [1: 1, 2: 1, 3: 2, 4: 3] | [2, 1, 1]         | {[1], [2]}   | [{failed}, {passed}, {passed}]
        Cases of another source come first | [1, 2, 3, 4, 5, 6]  | [3: 1, 4: 1, 5: 2, 6: 3] | [2, 1, 1]         | {[1], [2]}   | [{passed}, {passed}, {passed}]
        Row with no result                 | [1, 2, 4]           | [1: 1, 2: 1, 4: 3]       | [2, 1, 1]         | []           | [{passed}, {}, {passed}]
        One case of two has no result      | [1, 3, 4]           | [1: 1, 3: 2, 4: 3]       | [2, 1, 1]         | []           | [{}, {passed}, {passed}]
        The only result of two cases       | [1, 3, 4]           | [1: 1, 3: 2, 4: 3]       | [2, 1, 1]         | [1]          | [{failed}, {passed}, {passed}]
        """)
    void marksARowByTheCasesThatStateIt(
            List<Integer> casesWithAResult,
            Map<String, Integer> rowOfEachCase,
            List<Integer> casesOfEachRow,
            List<Integer> failedCases,
            List<Set<String>> roleOfEachRow) {
        Table table = TableParser.parse("""
            Value
            {1, 2}
            {0xF, 15}
            4
            """);
        List<RowResult> results = casesWithAResult.stream()
                .map(position -> new RowResult(position, !failedCases.contains(position), null, "Case " + position))
                .map(result -> Optional.ofNullable(rowOfEachCase.get(String.valueOf(result.rowIndex())))
                        .map(row -> result.inRow(new StatedRow(row, casesOfEachRow.get(row - 1))))
                        .orElse(result))
                .toList();

        RowRoles rowRoles = new RowRoles(
                RowCases.statedOr(results, () -> RowCases.byPosition(table, new ExpandingColumns(Set.of(0)), results)));

        assertThat(IntStream.range(0, table.rows().size())
                        .mapToObj(rowRoles::roleFor)
                        .map(RowRolesTest::tokensOf)
                        .toList())
                .isEqualTo(roleOfEachRow);
    }

    private static Set<String> tokensOf(Set<CellRole> roles) {
        return roles.stream().map(CellRole::token).collect(Collectors.toSet());
    }
}
