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

import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * Finds the column of an earlier table that each column of a table now comes from: the one with
 * the same header or, in a table with as many columns, the one that was renamed in its place.
 */
final class ColumnPairs {

    private ColumnPairs() {}

    /**
     * @return for each column now, its position in the earlier table, or nothing for a new column
     */
    static List<OptionalInt> of(List<Column> before, List<Column> now) {
        return IntStream.range(0, now.size())
                .mapToObj(position -> {
                    int sameHeader = before.indexOf(now.get(position));
                    return sameHeader >= 0 ? OptionalInt.of(sameHeader) : renamedAt(position, before, now);
                })
                .toList();
    }

    private static OptionalInt renamedAt(int position, List<Column> before, List<Column> now) {
        boolean renamed = before.size() == now.size()
                && before.get(position).kind() == now.get(position).kind()
                && !now.contains(before.get(position));
        return renamed ? OptionalInt.of(position) : OptionalInt.empty();
    }
}
