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

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads a value that a failure states as text. JUnit writes the text of the value itself; AssertJ
 * puts quotes round a text, also inside a collection, and a letter behind some numbers.
 */
final class StatedValue {

    private static final Pattern QUOTED = Pattern.compile("\"(.*)\"|'(.*)'", Pattern.DOTALL);
    private static final Pattern NUMBER = Pattern.compile("(-?\\d+(?:\\.\\d+)?(?:E-?\\d+)?)[LlFfDd]?");

    private StatedValue() {}

    /** Whether the text states the value of the cell. */
    static boolean states(String text, Object cell) {
        if (text == null || cell == null) {
            return text == null && cell == null;
        }
        if (cell instanceof Collection<?> || cell instanceof Map<?, ?>) {
            return withoutQuotes(text).equals(withoutQuotes(textOf(cell)));
        }
        return text.equals(cell.toString()) || unquoted(text).equals(cell.toString()) || sameNumber(text, cell);
    }

    /**
     * The actual value as a cell would have it.
     *
     * @param expectedAsStated the expected value that the same failure states
     * @param cell             the cell that holds the expected value
     */
    static String asCell(String actual, String expectedAsStated, Object cell) {
        if (actual == null || expectedAsStated == null || expectedAsStated.equals(cell.toString())) {
            return actual;
        }
        Matcher number = NUMBER.matcher(actual);
        return number.matches() ? number.group(1) : unquoted(actual);
    }

    private static String unquoted(String text) {
        Matcher quoted = QUOTED.matcher(text);
        return quoted.matches() ? Optional.ofNullable(quoted.group(1)).orElseGet(() -> quoted.group(2)) : text;
    }

    private static boolean sameNumber(String text, Object cell) {
        Matcher stated = NUMBER.matcher(text);
        Matcher written = NUMBER.matcher(cell.toString());
        return stated.matches()
                && written.matches()
                && new BigDecimal(stated.group(1)).compareTo(new BigDecimal(written.group(1))) == 0;
    }

    private static String withoutQuotes(String text) {
        return text.replace("\"", "");
    }

    private static String textOf(Object value) {
        if (value instanceof Map<?, ?> map) {
            return map.entrySet().stream()
                    .map(entry -> textOf(entry.getKey()) + "=" + textOf(entry.getValue()))
                    .collect(Collectors.joining(", ", "{", "}"));
        }
        if (value instanceof Collection<?> values) {
            return values.stream().map(StatedValue::textOf).collect(Collectors.joining(", ", "[", "]"));
        }
        return String.valueOf(value);
    }
}
