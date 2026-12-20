package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.parser.Table;
import org.tabletest.parser.TableParser;

import java.util.List;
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

    private static Set<String> tokensOf(Set<CellRole> roles) {
        return roles.stream().map(CellRole::token).collect(Collectors.toSet());
    }
}
