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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The lines that the old code gave, with the characters marked that the expected lines do not have.
 * What the old lines miss has no mark: the expected lines stand beside them.
 */
record MarkedText(List<List<Part>> lines) {

    /**
     * A part of a line.
     *
     * @param name the name of a wrong part that a reader cannot see, or null
     */
    record Part(String text, boolean wrong, String name) {}

    private static final Pattern CHARACTER = Pattern.compile("\\X");
    private static final Predicate<String> INVISIBLE = Pattern.compile(
                    "[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}\\u00a0\\u2000-\\u200a\\u202f\\u3000]")
            .asMatchPredicate();
    private static final Map<String, String> NAMES = Map.of(
            "\r", "CR", "\n", "LF", "\t", "TAB", "\u00a0", "NBSP", "\u00ad", "SHY", "\u200b", "ZWSP", "\ufeff", "BOM");

    static MarkedText of(List<String> old, List<String> expected) {
        List<Optional<Integer>> partners = partners(old, expected);
        List<List<Part>> lines = new ArrayList<>();
        int nextExpected = 0;
        for (int position = 0; position < old.size(); position++) {
            String line = old.get(position);
            if (partners.get(position).isPresent()) {
                nextExpected = partners.get(position).get() + 1;
                lines.add(line.isEmpty() ? List.of() : List.of(new Part(line, false, null)));
            } else {
                boolean hasCounterpart =
                        nextExpected < expected.size() && !partners.contains(Optional.of(nextExpected));
                lines.add(marked(line, hasCounterpart ? expected.get(nextExpected++) : ""));
            }
        }
        return new MarkedText(List.copyOf(lines));
    }

    private static List<Part> marked(String line, String expected) {
        if (line.isEmpty()) {
            return List.of(new Part("", true, "empty line"));
        }
        List<String> characters = charactersOf(line);
        List<Optional<Integer>> partners = partners(characters, charactersOf(expected));
        List<Part> parts = new ArrayList<>();
        for (int position = 0; position < characters.size(); position++) {
            Part next = partOf(characters.get(position), partners.get(position).isEmpty());
            Part last = parts.isEmpty() ? null : parts.get(parts.size() - 1);
            if (last != null && last.name() == null && next.name() == null && last.wrong() == next.wrong()) {
                parts.set(parts.size() - 1, new Part(last.text() + next.text(), last.wrong(), null));
            } else {
                parts.add(next);
            }
        }
        return List.copyOf(parts);
    }

    private static Part partOf(String character, boolean wrong) {
        return new Part(character, wrong, wrong && INVISIBLE.test(character) ? nameOf(character) : null);
    }

    private static String nameOf(String character) {
        return NAMES.getOrDefault(character, "U+%04X".formatted(character.codePointAt(0)));
    }

    /** The characters as a reader sees them, so an emoji of several code points is one. */
    private static List<String> charactersOf(String text) {
        return CHARACTER.matcher(text).results().map(MatchResult::group).toList();
    }

    /**
     * Pairs equal items so that as many as possible keep their order.
     *
     * @return for each old item, the position of its partner, or nothing where it has none
     */
    private static List<Optional<Integer>> partners(List<String> old, List<String> expected) {
        int[][] common = new int[old.size() + 1][expected.size() + 1];
        for (int i = old.size() - 1; i >= 0; i--) {
            for (int j = expected.size() - 1; j >= 0; j--) {
                common[i][j] = old.get(i).equals(expected.get(j))
                        ? common[i + 1][j + 1] + 1
                        : Math.max(common[i + 1][j], common[i][j + 1]);
            }
        }
        List<Optional<Integer>> partners = new ArrayList<>();
        int j = 0;
        for (int i = 0; i < old.size(); i++) {
            while (j < expected.size() && !old.get(i).equals(expected.get(j)) && common[i][j + 1] >= common[i + 1][j]) {
                j++;
            }
            boolean paired = j < expected.size() && old.get(i).equals(expected.get(j));
            partners.add(paired ? Optional.of(j++) : Optional.empty());
        }
        return partners;
    }

    /** The lines as a template reads them. */
    List<List<Map<String, Object>>> toModel() {
        return lines.stream()
                .map(line -> line.stream().map(MarkedText::toModel).toList())
                .toList();
    }

    private static Map<String, Object> toModel(Part part) {
        Map<String, Object> model = new HashMap<>();
        model.put("text", part.text());
        model.put("wrong", part.wrong());
        model.put("name", part.name());
        return model;
    }
}
