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
package org.tabletest.reporter.junit;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Reads a value that a failure states as text, so that the recorder can say which cell a failure is
 * about. JUnit writes the text of the value itself; AssertJ puts quotes round a text, also inside a
 * collection, and a letter behind some numbers.
 */
final class StatedValue {

    private static final Pattern QUOTED = Pattern.compile("\"(.*)\"|'(.*)'", Pattern.DOTALL);
    private static final Pattern WHOLE_NUMBER = Pattern.compile("-?\\d+");
    private static final Pattern NUMBER = Pattern.compile("(-?\\d+(?:\\.\\d+)?(?:E-?\\d+)?)[LlFfDd]?");

    private StatedValue() {}

    /** Whether the text states the value of the cell. */
    static boolean states(String text, Object cell) {
        if (text == null || cell == null) {
            return text == null && cell == null;
        }
        if (cell instanceof Collection<?> || cell instanceof Map<?, ?>) {
            return withoutQuotes(text).equals(withoutQuotes(textOf(cell)))
                    || (cell instanceof List<?> list && notationOf(text, list).isPresent());
        }
        return text.equals(cell.toString()) || unquoted(text).equals(cell.toString()) || sameNumber(text, cell);
    }

    /**
     * The actual value as a cell would have it: a list where the cell is a list and the failure
     * writes the expected one in a known notation, and otherwise a text.
     *
     * @param expectedAsStated the expected value that the same failure states
     * @param cell             the cell that holds the expected value
     */
    static Object asCell(String actual, String expectedAsStated, Object cell) {
        if (actual == null || expectedAsStated == null) {
            return actual;
        }
        if (cell instanceof List<?> list) {
            return notationOf(expectedAsStated, list)
                    .flatMap(notation -> notation.elementsOf(actual))
                    .<Object>map(elements -> elements)
                    .orElse(actual);
        }
        if (expectedAsStated.equals(cell.toString())) {
            return actual;
        }
        Matcher number = NUMBER.matcher(actual);
        return number.matches() ? numberAs(cell, number.group(1)) : unquoted(actual);
    }

    /** A whole number that Java writes as a decimal, in a column of whole numbers: 40 for 40.0. */
    private static String numberAs(Object cell, String number) {
        BigDecimal value = new BigDecimal(number);
        boolean whole = value.stripTrailingZeros().scale() <= 0;
        return whole && WHOLE_NUMBER.matcher(cell.toString()).matches()
                ? value.toBigInteger().toString()
                : number;
    }

    /** The ways in which a failure writes a list as text. */
    private enum ListNotation {
        /** AssertJ: each element in quotes, and a long list with one element on each line. */
        QUOTED_ELEMENTS(Pattern.compile("\\[\"(.*)\"]", Pattern.DOTALL), Pattern.compile("\",(?: |\\n +)\"")),
        /** A test that joins the lines of the cell into one text. */
        JOINED_LINES(Pattern.compile("\"?(.*?)\"?", Pattern.DOTALL), Pattern.compile("\\n")),
        /** The text of a Java list. */
        PLAIN_ELEMENTS(Pattern.compile("\\[(.*)]", Pattern.DOTALL), Pattern.compile(", "));

        private final Pattern list;
        private final Pattern separator;

        ListNotation(Pattern list, Pattern separator) {
            this.list = list;
            this.separator = separator;
        }

        Optional<List<String>> elementsOf(String text) {
            if (text.equals("[]")) {
                return Optional.of(List.of());
            }
            Matcher matcher = list.matcher(text);
            return matcher.matches() ? Optional.of(List.of(separator.split(matcher.group(1), -1))) : Optional.empty();
        }
    }

    /** The notation in which the text states the list, if it does. */
    private static Optional<ListNotation> notationOf(String text, List<?> list) {
        List<String> elements = list.stream().map(String::valueOf).toList();
        return Stream.of(ListNotation.values())
                .filter(notation -> notation.elementsOf(text).equals(Optional.of(elements)))
                .findFirst();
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
