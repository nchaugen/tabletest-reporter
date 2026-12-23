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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * What the page says of the old results of one row: one note where all its test cases gave the
 * same, and otherwise one for each other result, with the values of the cases that gave it.
 */
record OldResultNotes(List<Note> notes) {

    /**
     * An old result of a row.
     *
     * @param cases the values of the test cases it belongs to, or null where the row tells already
     */
    record Note(OldResult result, String cases) {}

    static OldResultNotes of(RecordedRow row, List<OldResult> results) {
        if (results.isEmpty()) {
            return new OldResultNotes(List.of(new Note(new OldResult.NotRecorded(), null)));
        }
        Map<OldResult, List<Integer>> casesByResult = IntStream.range(0, results.size())
                .boxed()
                .collect(Collectors.groupingBy(results::get, LinkedHashMap::new, Collectors.toList()));
        if (casesByResult.size() == 1) {
            return new OldResultNotes(List.of(new Note(results.get(0), null)));
        }
        List<OldResult> others = casesByResult.keySet().stream()
                .filter(result -> !(result instanceof OldResult.Same))
                .toList();
        boolean rowTellsWhichCases = others.size() == 1
                && isAnotherValue(others.get(0))
                && valueSetsIn(row).size() == 1;
        return new OldResultNotes(others.stream()
                .map(result -> new Note(result, rowTellsWhichCases ? null : valuesOf(casesByResult.get(result), row)))
                .toList());
    }

    /** Whether the old code gave another result than the one expected now. A failed value is red in its set. */
    static boolean isAnotherValue(OldResult result) {
        return result instanceof OldResult.Gave || result instanceof OldResult.Failed;
    }

    private static String valuesOf(List<Integer> cases, RecordedRow row) {
        List<Integer> valueSets = valueSetsIn(row);
        return cases.stream()
                .map(position -> valueSets.stream()
                        .map(column -> String.valueOf(
                                row.cases().get(position).values().get(column)))
                        .collect(Collectors.joining(" and ")))
                .collect(Collectors.joining(", "));
    }

    /** The columns that vary between the cases of the row. */
    static List<Integer> valueSetsIn(RecordedRow row) {
        return IntStream.range(0, row.cells().size())
                .filter(column -> row.cells().get(column) instanceof Set<?>)
                .filter(column -> row.cases().stream()
                        .noneMatch(testCase ->
                                row.cells().get(column).equals(testCase.values().get(column))))
                .boxed()
                .toList();
    }
}
