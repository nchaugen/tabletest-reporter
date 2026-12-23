/*
 * Copyright 2025-present Nils Christian Haugen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Wrong characters")
class MarkedTextTest {

    @DisplayName("Marks what the old code gave wrong")
    @Description("""
        The old code gave some lines, and the test expects others now. The marked lines have each wrong
        part between « and ». Nothing marks a missing part.
        """)
    @TableTest("""
        Scenario                     | Old Lines                       | Expected Lines              | Marked Lines?
        One space too many           | ['name  | age', 'Ann   | 30']   | ['name | age', 'Ann  | 30'] | ['name « »| age', 'Ann  « »| 30']
        One line wrong               | ['name | age', 'Ann | 30']      | ['name | age', 'Ann  | 30'] | ['name | age', 'Ann | 30']
        Another word                 | ['name | age', 'Ann  | 30']     | ['name | age', 'Ann  | 31'] | ['name | age', 'Ann  | 3«0»']
        One line too many            | ['name | age', '', 'Ann  | 30'] | ['name | age', 'Ann  | 30'] | ['name | age', '«empty line»', 'Ann  | 30']
        One line missing             | ['name | age']                  | ['name | age', 'Ann  | 30'] | 'name | age'
        Emoji of several code points | ['👨‍👩‍👧 | 3']                  | ['👩 | 3']                  | ['«👨‍👩‍👧» | 3']
        """)
    void marksWhatTheOldCodeGaveWrong(
            @Lines List<String> oldLines, @Lines List<String> expectedLines, @Lines List<String> markedLines) {
        assertThat(marked(MarkedText.of(oldLines, expectedLines))).isEqualTo(markedLines);
    }

    @DisplayName("Names a wrong character that nobody can see")
    @Description("""
        The old code gave the expected line with one more character after the name.
        """)
    @TableTest("""
        Scenario                         | Character Code | Expected Line | Marked Line?
        Carriage return                  | 000D           | 'name | age'  | 'name«CR» | age'
        Tab                              | 0009           | 'name | age'  | 'name«TAB» | age'
        Space that does not break a line | 00A0           | 'name | age'  | 'name«NBSP» | age'
        Character with no short name     | 2028           | 'name | age'  | 'name«U+2028» | age'
        Ordinary space                   | 0020           | 'name | age'  | 'name « »| age'
        """)
    void namesAnInvisibleCharacter(String characterCode, String expectedLine, String markedLine) {
        String character = Character.toString(Integer.parseInt(characterCode, 16));
        String oldLine = expectedLine.replace("name", "name" + character);

        assertThat(marked(MarkedText.of(List.of(oldLine), List.of(expectedLine))))
                .containsExactly(markedLine);
    }

    private static List<String> marked(MarkedText text) {
        return text.lines().stream()
                .map(line -> line.stream().map(MarkedTextTest::marked).collect(Collectors.joining()))
                .toList();
    }

    private static String marked(MarkedText.Part part) {
        String text = part.name() == null ? part.text() : part.name();
        return part.wrong() ? "«" + text + "»" : text;
    }
}
