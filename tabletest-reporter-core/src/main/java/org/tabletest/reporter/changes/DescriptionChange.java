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

import org.tabletest.reporter.description.HtmlDescription;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Writes a description that changed as HTML, with the words marked that it lost and gained. The
 * blocks and the markup are those of the description now, so the HTML stays well formed.
 */
public final class DescriptionChange {

    private static final Pattern TOKEN = Pattern.compile("<[^>]+>|\\s+|[^<\\s]+");
    private static final Pattern BLOCK_TAG = Pattern.compile("</?(p|ul|ol|li|pre)\\b[^>]*>");

    private final StringBuilder out = new StringBuilder();
    private String space = "";
    private boolean afterWord;
    private boolean afterLostWords;
    private boolean insideGained;

    private DescriptionChange() {}

    /** The marked description, or nothing where the words are the same. A run can lack a description. */
    public static Optional<String> between(String before, String now) {
        List<String> old = tokensOf(before);
        List<String> current = tokensOf(now);
        return wordsIn(old).equals(wordsIn(current))
                ? Optional.empty()
                : Optional.of(new DescriptionChange().marked(comparableIn(old), current));
    }

    private static List<String> tokensOf(String description) {
        return description == null
                ? List.of()
                : TOKEN.matcher(HtmlDescription.of(description, "description"))
                        .results()
                        .map(MatchResult::group)
                        .toList();
    }

    private static List<String> wordsIn(List<String> tokens) {
        return tokens.stream().filter(DescriptionChange::isWord).toList();
    }

    /** The words and the blocks. A block keeps the words of its own from those of the next one. */
    private static List<String> comparableIn(List<String> tokens) {
        return tokens.stream().filter(DescriptionChange::isComparable).toList();
    }

    private static boolean isComparable(String token) {
        return isWord(token) || BLOCK_TAG.matcher(token).matches();
    }

    private static boolean isWord(String token) {
        return !token.isBlank() && !token.startsWith("<");
    }

    private String marked(List<String> old, List<String> current) {
        Map<Integer, Integer> oldByNow = oldPositionsByNow(OrderedPairs.of(old, comparableIn(current)));
        int nextOld = 0;
        int position = 0;
        for (String token : current) {
            if (token.isBlank()) {
                space = token;
                continue;
            }
            boolean comparable = isComparable(token);
            if (comparable || !token.startsWith("</")) {
                int kept = nextKept(oldByNow, position, old.size());
                lost(old.subList(nextOld, kept));
                nextOld = kept;
            }
            boolean isKept = comparable && oldByNow.containsKey(position);
            if (isWord(token)) {
                word(token, !isKept);
            } else {
                tag(token);
            }
            nextOld += isKept ? 1 : 0;
            position += comparable ? 1 : 0;
        }
        lost(old.subList(nextOld, old.size()));
        endGained();
        return out.toString();
    }

    private static Map<Integer, Integer> oldPositionsByNow(List<Optional<Integer>> partners) {
        Map<Integer, Integer> oldByNow = new HashMap<>();
        for (int old = 0; old < partners.size(); old++) {
            int position = old;
            partners.get(old).ifPresent(now -> oldByNow.put(now, position));
        }
        return oldByNow;
    }

    /** The old position of the first token from here on that both descriptions have. */
    private static int nextKept(Map<Integer, Integer> oldByNow, int position, int none) {
        return oldByNow.entrySet().stream()
                .filter(pair -> pair.getKey() >= position)
                .mapToInt(Map.Entry::getValue)
                .min()
                .orElse(none);
    }

    private void word(String word, boolean gained) {
        String gap = space.isEmpty() && afterLostWords ? " " : space;
        if (!gained) {
            endGained();
        }
        out.append(gap);
        if (gained && !insideGained) {
            out.append("<ins>");
            insideGained = true;
        }
        out.append(word);
        space = "";
        afterWord = true;
        afterLostWords = false;
    }

    private void tag(String tag) {
        endGained();
        boolean isBlock = BLOCK_TAG.matcher(tag).matches();
        boolean opensAfterLostWords = afterLostWords && !isBlock && !tag.startsWith("</");
        out.append(space.isEmpty() && opensAfterLostWords ? " " : space).append(tag);
        space = "";
        afterWord = afterWord && !isBlock;
        afterLostWords = afterLostWords && !isBlock && !opensAfterLostWords;
    }

    private void lost(List<String> tokens) {
        List<String> words = new ArrayList<>(wordsIn(tokens));
        if (words.isEmpty()) {
            return;
        }
        endGained();
        out.append(space.isEmpty() && afterWord ? " " : space)
                .append("<del>")
                .append(String.join(" ", words))
                .append("</del>");
        space = "";
        afterWord = true;
        afterLostWords = true;
    }

    private void endGained() {
        if (insideGained) {
            out.append("</ins>");
            insideGained = false;
        }
    }
}
