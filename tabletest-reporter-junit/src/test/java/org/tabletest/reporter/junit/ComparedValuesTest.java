package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.function.Executable;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Compared values")
public class ComparedValuesTest {

    @DisplayName("Records the two values that a failed assertion compared")
    @Description("""
        A failure can state the two values apart from its message. The recorder takes them as the
        assertion library gives them: AssertJ puts quotes round a text, and JUnit does not. When
        the failure does not state them, the report has the message only.
        """)
    @TableTest("""
        Scenario                          | Failure                           | Compared Values?
        A JUnit comparison                | 'assertEquals("a", "b")'          | [expected: a, actual: b]
        An AssertJ comparison             | 'assertThat("b").isEqualTo("a")'  | [expected: '"a"', actual: '"b"']
        A comparison of numbers           | assertEquals(1, 2)                | [expected: '1', actual: '2']
        An assertion that compares no two | assertThat(List.of(1)).hasSize(2) | [:]
        A missing exception               | assertThrows(Exception.class)     | [:]
        Several failures in one           | assertAll(...)                    | [:]
        An exception of the tested code   | throw new IllegalStateException() | [:]
        """)
    void recordsTheValuesOfAFailure(Throwable failure, Map<String, String> comparedValues) {
        assertThat(ComparedValues.of(failure)
                        .map(values -> Map.of("expected", values.expected(), "actual", values.actual()))
                        .orElse(Map.of()))
                .isEqualTo(comparedValues);
    }

    @DisplayName("Keeps null apart from the text null")
    @TableTest("""
        Scenario      | Failure                     | Expected Value?
        A null value  | 'assertEquals(null, "b")'   |
        The text null | 'assertEquals("null", "b")' | null
        """)
    void keepsNullApartFromTheTextNull(Throwable failure, String expectedValue) {
        assertThat(ComparedValues.of(failure).orElseThrow().expected()).isEqualTo(expectedValue);
    }

    /** The failure of the assertion that the cell holds as code. */
    @TypeConverter
    public static Throwable failureOf(String code) {
        return switch (code) {
            case "assertEquals(\"a\", \"b\")" -> thrownBy(() -> assertEquals("a", "b"));
            case "assertEquals(null, \"b\")" -> thrownBy(() -> assertEquals(null, "b"));
            case "assertEquals(\"null\", \"b\")" -> thrownBy(() -> assertEquals("null", "b"));
            case "assertEquals(1, 2)" -> thrownBy(() -> assertEquals(1, 2));
            case "assertThat(\"b\").isEqualTo(\"a\")" ->
                thrownBy(() -> assertThat("b").isEqualTo("a"));
            case "assertThat(List.of(1)).hasSize(2)" ->
                thrownBy(() -> assertThat(List.of(1)).hasSize(2));
            case "assertThrows(Exception.class)" -> thrownBy(() -> assertThrows(Exception.class, () -> {}));
            case "assertAll(...)" -> thrownBy(() -> assertAll(() -> assertEquals(1, 2), () -> assertEquals(3, 4)));
            case "throw new IllegalStateException()" -> new IllegalStateException();
            default -> throw new IllegalArgumentException("No failure for " + code);
        };
    }

    private static Throwable thrownBy(Executable assertion) {
        return assertThrows(Throwable.class, assertion);
    }
}
