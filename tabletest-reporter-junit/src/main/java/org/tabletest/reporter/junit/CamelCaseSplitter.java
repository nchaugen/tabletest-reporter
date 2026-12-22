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

import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * Splits camelCase and PascalCase names into separate words.
 * <p>
 * Detects word boundaries in camelCase/PascalCase naming conventions and
 * inserts separators at appropriate positions. Handles acronyms correctly
 * (e.g., "XMLParser" → "XML", "Parser"). Works on code points, so a letter outside the Basic
 * Multilingual Plane is one letter too.
 */
class CamelCaseSplitter {

    /**
     * Splits camelCase/PascalCase name with custom separator.
     * Character transformation is applied after splitting.
     *
     * @param name          the camelCase name to split
     * @param separator     separator to insert between words
     * @param charTransform transformation to apply to each code point
     * @return the split name with separators and transformed characters
     */
    static String split(String name, char separator, IntUnaryOperator charTransform) {
        if (name == null || name.isEmpty()) {
            return name;
        }

        int[] characters = name.codePoints().toArray();
        return IntStream.range(0, characters.length)
                .flatMap(i -> startsAWord(characters, i)
                        ? IntStream.of(separator, characters[i])
                        : IntStream.of(characters[i]))
                .map(charTransform)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    /**
     * Whether the character at position i starts a new word inside the name.
     * Handles acronyms correctly (e.g., "XMLParser" → "XML-Parser").
     */
    private static boolean startsAWord(int[] characters, int i) {
        if (i == 0 || !Character.isUpperCase(characters[i])) {
            return false;
        }

        int previous = characters[i - 1];
        if (Character.isLowerCase(previous) || Character.isDigit(previous)) {
            return true;
        }

        // Handle acronym boundary: "XMLParser" → i points to 'P'
        boolean nextIsLowerCase = i + 1 < characters.length && Character.isLowerCase(characters[i + 1]);
        return Character.isUpperCase(previous) && nextIsLowerCase;
    }
}
