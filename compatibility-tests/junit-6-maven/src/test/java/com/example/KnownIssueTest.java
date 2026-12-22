package com.example;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.TableTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Known Issue")
class KnownIssueTest {

    @DisplayName("Rounds to the nearest ten")
    @TableTest("""
            Value | Rounded?
            12    | 10
            // @known-issue: a five rounds down
            15    | 20
            """)
    void roundsToTheNearestTen(int value, int rounded) {
        assertEquals(rounded, value / 10 * 10);
    }
}
