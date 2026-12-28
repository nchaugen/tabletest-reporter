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
import java.util.List;
import java.util.Map;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;

/**
 * Gives each table of one test class a slug of its own, so that no two files of the class share a name.
 */
public final class TableSlugs {

    private TableSlugs() {}

    /**
     * The slugs of the tables, in the same order, with a number after each slug that occurs more than
     * once. The file of the class is in the same directory as the files of its tables, so a table with
     * the slug of the class gets a number too.
     */
    public static List<String> numbered(List<String> slugs, String classSlug) {
        Map<String, Long> frequency = slugs.stream().collect(groupingBy(slug -> slug, counting()));
        frequency.merge(classSlug, 1L, Long::sum);
        Map<String, Integer> counters = new HashMap<>();
        return slugs.stream()
                .map(slug -> frequency.get(slug) > 1 ? slug + "-" + counters.merge(slug, 1, Integer::sum) : slug)
                .toList();
    }
}
