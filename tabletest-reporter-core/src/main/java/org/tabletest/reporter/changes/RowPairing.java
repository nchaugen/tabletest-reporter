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
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Finds the row of an earlier table that each row of a table now comes from. The strongest sign
 * decides first, for all rows: the same cells, then the same scenario name, then the same inputs,
 * and last inputs where a value set gained or lost values.
 */
final class RowPairing {

    private final List<Column> columns;

    private RowPairing(List<Column> columns) {
        this.columns = columns;
    }

    /**
     * @return the rows now in their order, and then the removed rows in theirs
     */
    static List<RowChange> of(RecordedTable before, RecordedTable now) {
        return new RowPairing(now.columns())
                .pair(before.arrangedAs(now.columns()).rows(), now.rows());
    }

    private List<RowChange> pair(List<RecordedRow> before, List<RecordedRow> now) {
        List<RecordedRow> left = new ArrayList<>(before);
        List<Optional<RecordedRow>> found = new ArrayList<>(
                now.stream().map(row -> Optional.<RecordedRow>empty()).toList());
        for (BiPredicate<List<Object>, List<Object>> sign : signsOfTheSameRow()) {
            for (int position = 0; position < now.size(); position++) {
                if (found.get(position).isEmpty()) {
                    List<Object> cells = now.get(position).cells();
                    Optional<RecordedRow> source = left.stream()
                            .filter(row -> sign.test(row.cells(), cells))
                            .findFirst();
                    source.ifPresent(row -> left.removeIf(other -> other == row));
                    found.set(position, source);
                }
            }
        }
        return Stream.concat(
                        IntStream.range(0, now.size())
                                .mapToObj(
                                        position -> new RowChange(found.get(position), Optional.of(now.get(position)))),
                        left.stream().map(row -> new RowChange(Optional.of(row), Optional.empty())))
                .toList();
    }

    private List<BiPredicate<List<Object>, List<Object>>> signsOfTheSameRow() {
        return List.of(
                (before, now) -> everyKnown(before, now, column -> true, Objects::equals),
                (before, now) -> everyKnown(before, now, Column::isScenario, RowPairing::sameName),
                (before, now) -> everyKnown(before, now, Column::isInput, Objects::equals),
                (before, now) -> everyKnown(before, now, Column::isInput, RowPairing::oneHoldsTheOther));
    }

    /** Compares the cells of some columns. A column that is new says nothing, and one must be known. */
    private boolean everyKnown(
            List<Object> before, List<Object> now, Predicate<Column> kind, BiPredicate<Object, Object> same) {
        List<Integer> known = IntStream.range(0, columns.size())
                .filter(position -> kind.test(columns.get(position)))
                .filter(position -> before.get(position) != RecordedTable.NO_CELL)
                .boxed()
                .toList();
        return !known.isEmpty()
                && known.stream().allMatch(position -> same.test(before.get(position), now.get(position)));
    }

    private static boolean sameName(Object before, Object now) {
        return before != null && before.equals(now);
    }

    private static boolean oneHoldsTheOther(Object before, Object now) {
        return Objects.equals(before, now)
                || (before instanceof Set<?> values && values.containsAll(valuesOf(now)))
                || (now instanceof Set<?> others && others.containsAll(valuesOf(before)));
    }

    private static Set<?> valuesOf(Object cell) {
        return cell instanceof Set<?> values ? values : Collections.singleton(cell);
    }
}
