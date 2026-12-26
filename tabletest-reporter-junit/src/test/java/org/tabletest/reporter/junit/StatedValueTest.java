package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Stated values")
class StatedValueTest {

    @DisplayName("Knows a cell in the words of the assertion library")
    @Description("""
        A failure states the expected value as text, and each library writes a value in its own way.
        A blank cell or text is a value that is null.
        """)
    @TableTest("""
        Scenario                         | Cell         | Stated Text      | Is The Cell?
        Text as JUnit writes it          | adult        | adult            | true
        Text as AssertJ writes it        | adult        | '"adult"'        | true
        Another text                     | adult        | child            | false
        Whole number read as a decimal   | 50           | 50.0             | true
        Long number as AssertJ writes it | 50           | 50L              | true
        Decimal with one more zero       | 2.5          | 2.50             | true
        Another number                   | 50           | 40               | false
        List as JUnit writes it          | [a, b]       | '[a, b]'         | true
        List as AssertJ writes it        | [a, b]       | '["a", "b"]'     | true
        List in another order            | [a, b]       | '[b, a]'         | false
        List of one value                | a            | '[a]'            | false
        List joined to a text of lines   | [a, b]       | 'a\\nb'          | true
        Map as JUnit writes it           | [a: 1, b: 2] | '{a=1, b=2}'     | true
        Map as AssertJ writes it         | [a: 1, b: 2] | '{"a"=1, "b"=2}' | true
        Null in a blank cell             |              |                  | true
        Text in a blank cell             |              | adult            | false
        Null in a cell with text         | adult        |                  | false
        """)
    void knowsACellInTheWordsOfTheLibrary(Object cell, String statedText, boolean isTheCell) {
        assertThat(StatedValue.states(withLineBreaks(statedText), cell)).isEqualTo(isTheCell);
    }

    @DisplayName("Reads the lines of the old result")
    @Description("""
        A failure states the expected and the actual value as text, where `\\n` is a line break. The
        expected text tells how the library writes the lines of the cell, and the actual text is read in
        the same way.
        """)
    @TableTest("""
        Scenario                    | Expected Cell            | Stated Expected                  | Stated Actual                     | Old Lines?
        AssertJ compares lists      | ['name|age', '"Ann"|30'] | '["name|age", ""Ann"|30"]'       | '["name|age", ""Ann" |30"]'       | ['name|age', '"Ann" |30']
        AssertJ compares long lists | ['name|age', '"Ann"|30'] | '["name|age",\\n    ""Ann"|30"]' | '["name|age",\\n    ""Ann" |30"]' | ['name|age', '"Ann" |30']
        AssertJ compares texts      | ['name|age', '"Ann"|30'] | '"name|age\\n"Ann"|30"'          | '"name|age\\n"Ann" |30"'          | ['name|age', '"Ann" |30']
        JUnit compares lists        | ['name|age', '"Ann"|30'] | '[name|age, "Ann"|30]'           | '[name|age, "Ann" |30]'           | ['name|age', '"Ann" |30']
        JUnit compares texts        | ['name|age', '"Ann"|30'] | 'name|age\\n"Ann"|30'            | 'name|age\\n"Ann" |30'            | ['name|age', '"Ann" |30']
        Old result has no lines     | ['name|age', '"Ann"|30'] | '["name|age", ""Ann"|30"]'       | '[]'                              | []
        """)
    void readsTheLinesOfTheOldResult(
            @Lines List<String> expectedCell,
            String statedExpected,
            String statedActual,
            @Lines List<String> oldLines) {
        assertThat(StatedValue.asCell(withLineBreaks(statedActual), withLineBreaks(statedExpected), expectedCell))
                .isEqualTo(oldLines);
    }

    @DisplayName("Reads the old result in the words of the cell")
    @Description("""
        A failure states the expected and the actual value as text. The expected text tells how the
        library writes the cell, and the actual text is read in the same way.
        """)
    @TableTest("""
        Scenario                             | Expected Cell | Stated Expected | Stated Actual | Old Result?
        Text as JUnit writes it              | adult         | adult           | child         | child
        Text as AssertJ writes it            | adult         | '"adult"'       | '"child"'     | child
        Long number as AssertJ writes it     | 50            | 50L             | 40L           | 40
        Whole number as a decimal of Java    | 50            | 50.0            | 40.0          | 40
        Decimal in a column of whole numbers | 50            | 50.0            | 40.5          | 40.5
        Decimal in a column of decimals      | 2.5           | 2.5             | 3.0           | 3.0
        Null in place of a text              | adult         | adult           |               |
        """)
    void readsTheOldResultInTheWordsOfTheCell(
            Object expectedCell, String statedExpected, String statedActual, Object oldResult) {
        assertThat(StatedValue.asCell(statedActual, statedExpected, expectedCell))
                .isEqualTo(oldResult);
    }

    private static String withLineBreaks(String text) {
        return text == null ? null : text.replace("\\n", "\n");
    }
}
