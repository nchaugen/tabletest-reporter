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

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;

/**
 * Gives each table of one test class a slug of its own, so that no two files of the class share a name.
 */
public final class TableSlugs {

    private TableSlugs() {}

    /**
     * The slugs of the tables, in the same order, with a number after each slug that occurs more than
     * once. A number that gives the slug of another table, or of the class, is skipped. The file of the
     * class is in the same directory as the files of its tables, so a table with the slug of the class
     * gets a number too.
     */
    public static List<String> numbered(List<String> slugs, String classSlug) {
        Map<String, Long> frequency =
                Stream.concat(slugs.stream(), Stream.of(classSlug)).collect(groupingBy(slug -> slug, counting()));
        Map<String, Iterator<String>> freeSlugs = new HashMap<>();
        return slugs.stream()
                .map(slug -> frequency.get(slug) > 1
                        ? freeSlugs
                                .computeIfAbsent(slug, shared -> freeSlugs(shared, frequency.keySet()))
                                .next()
                        : slug)
                .toList();
    }

    private static Iterator<String> freeSlugs(String slug, Set<String> taken) {
        return IntStream.iterate(1, number -> number + 1)
                .mapToObj(number -> slug + "-" + number)
                .filter(candidate -> !taken.contains(candidate))
                .iterator();
    }
}
