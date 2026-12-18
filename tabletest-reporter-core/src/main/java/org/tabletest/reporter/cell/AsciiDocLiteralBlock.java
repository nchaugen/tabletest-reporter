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
package org.tabletest.reporter.cell;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Writes a cell that holds blocks of text as AsciiDoc literal blocks, which show text exactly as
 * written: a {@code lines} cell as one block, and a {@code named-lines} cell as a description list
 * with one block under each name. Any other cell is left to the template.
 *
 * <p>Inside a literal block every character stands for itself, so a line needs changing only where
 * Asciidoctor would otherwise read it: a pipe would end the table cell, a preprocessor directive
 * would run, trailing whitespace would be trimmed, and a blank line at either end would be dropped.
 * Callouts are switched off for the block, so a line ending in {@code <1>} stays as written.
 *
 * <p>Inside a table Asciidoctor drops a line that starts with {@code //}, even in a literal block.
 * A block that holds one therefore turns on attribute substitution, starts that line with
 * {@code {empty}}, and escapes every attribute reference of its own.
 */
public final class AsciiDocLiteralBlock {

    private static final String LINES = "lines";
    private static final String NAMED_LINES = "named-lines";
    private static final String NO_CALLOUTS = "subs=-callouts";
    private static final String NO_CALLOUTS_WITH_ATTRIBUTES = "subs=\"-callouts,+attributes\"";
    private static final String EMPTY_ATTRIBUTE = "{empty}";
    private static final int SHORTEST_FENCE = 4;
    private static final String NO_BREAK_SPACE = "\u00a0";
    private static final String SPACE_GLYPH = "\u2423";
    private static final String TAB_GLYPH = "\u21E5";
    private static final Pattern DIRECTIVE = Pattern.compile("\\\\?(?:include|ifdef|ifndef|ifeval|endif)::.*\\[.*]");
    private static final Pattern TRAILING_WHITESPACE = Pattern.compile("[ \\t]+$");
    private static final Pattern COMMENT = Pattern.compile("//(?!/).*");
    private static final Pattern ATTRIBUTE_REFERENCE = Pattern.compile("(?=\\{(?:\\w[\\w-]*|(?:set|counter2?):.+?)})");

    private AsciiDocLiteralBlock() {}

    /**
     * The cell as literal blocks, under an attribute list carrying the column's roles — or empty
     * when the column has neither block role, or the value is not blocks of lines.
     */
    public static Optional<String> of(Object value, Collection<String> roles) {
        if (roles.contains(LINES)) {
            return linesOf(value).map(lines -> block(roleShorthand(roles), lines));
        }
        if (roles.contains(NAMED_LINES)) {
            return namedBlocksOf(value).map(blocks -> "[" + roleShorthand(roles) + "]\n" + blocks);
        }
        return Optional.empty();
    }

    private static Optional<String> namedBlocksOf(Object value) {
        if (!(value instanceof Map<?, ?> map) || map.isEmpty()) {
            return Optional.empty();
        }
        List<String> blocks = new ArrayList<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Optional<List<String>> lines = linesOf(entry.getValue());
            if (lines.isEmpty()) {
                return Optional.empty();
            }
            blocks.add("++" + entry.getKey() + "++::\n+\n" + block("", lines.get()));
        }
        return Optional.of(String.join("\n", blocks));
    }

    /** The value as lines of text, when it is a list of strings and holds at least one. */
    private static Optional<List<String>> linesOf(Object value) {
        if (!(value instanceof List<?> list) || list.isEmpty()) {
            return Optional.empty();
        }
        if (!list.stream().allMatch(String.class::isInstance)) {
            return Optional.empty();
        }
        return Optional.of(list.stream().map(String.class::cast).toList());
    }

    private static String roleShorthand(Collection<String> roles) {
        return roles.stream().map(role -> "." + role).collect(Collectors.joining());
    }

    /** The block under its attribute list, which leads with the given role shorthand if any. */
    private static String block(String roleShorthand, List<String> lines) {
        boolean holdsComment =
                lines.stream().anyMatch(line -> COMMENT.matcher(line).matches());
        String substitutions = holdsComment ? NO_CALLOUTS_WITH_ATTRIBUTES : NO_CALLOUTS;
        String attributes = roleShorthand.isEmpty() ? substitutions : roleShorthand + "," + substitutions;
        int first = firstWrittenLine(lines);
        int last = lastWrittenLine(lines);
        List<String> written = IntStream.range(0, lines.size())
                .mapToObj(index ->
                        index < first || index > last ? NO_BREAK_SPACE : written(lines.get(index), holdsComment))
                .toList();
        String fence = fenceAround(written);
        return "[" + attributes + "]\n" + fence + "\n" + String.join("\n", written) + "\n" + fence;
    }

    /** The first line that is not blank; Asciidoctor drops every blank line before it. */
    private static int firstWrittenLine(List<String> lines) {
        int index = 0;
        while (index < lines.size() && lines.get(index).isEmpty()) {
            index++;
        }
        return index;
    }

    /** The last line that is not blank; Asciidoctor drops every blank line after it. */
    private static int lastWrittenLine(List<String> lines) {
        int index = lines.size() - 1;
        while (index >= 0 && lines.get(index).isEmpty()) {
            index--;
        }
        return index;
    }

    private static String written(String line, boolean withAttributes) {
        String directiveEscaped = DIRECTIVE.matcher(line).matches() ? "\\" + line : line;
        String readAsText = withAttributes ? asTextUnderAttributes(directiveEscaped) : directiveEscaped;
        return withTrailingWhitespaceShown(readAsText.replace("|", "\\|"));
    }

    /** A line of a block that substitutes attributes: its references escaped, and a comment kept. */
    private static String asTextUnderAttributes(String line) {
        String escaped = ATTRIBUTE_REFERENCE.matcher(line).replaceAll("\\\\");
        return COMMENT.matcher(line).matches() ? EMPTY_ATTRIBUTE + escaped : escaped;
    }

    private static String withTrailingWhitespaceShown(String line) {
        Matcher trailing = TRAILING_WHITESPACE.matcher(line);
        if (!trailing.find()) {
            return line;
        }
        String glyphs = trailing.group().replace(" ", SPACE_GLYPH).replace("\t", TAB_GLYPH);
        return line.substring(0, trailing.start()) + glyphs;
    }

    /** The shortest delimiter of four or more dots that no line of the block equals. */
    private static String fenceAround(List<String> written) {
        String fence = ".".repeat(SHORTEST_FENCE);
        while (written.contains(fence)) {
            fence = fence + ".";
        }
        return fence;
    }
}
