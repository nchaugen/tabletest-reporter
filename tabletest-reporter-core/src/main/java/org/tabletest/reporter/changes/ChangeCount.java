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
import java.util.stream.Stream;

/**
 * Counts what a reader of the page finds: changed suites, new, changed and removed tables and rows, the rows for
 * which the old code gave another result, and the rows that fail now.
 */
public record ChangeCount(
        int changedSuites,
        int newTables,
        int changedTables,
        int removedTables,
        int newRows,
        int changedRows,
        int removedRows,
        int otherResults,
        int failing) {

    public static final ChangeCount NONE = new ChangeCount(0, 0, 0, 0, 0, 0, 0, 0, 0);

    /** The count of one suite with another description. */
    public static final ChangeCount CHANGED_SUITE = new ChangeCount(1, 0, 0, 0, 0, 0, 0, 0, 0);

    public ChangeCount plus(ChangeCount other) {
        return new ChangeCount(
                changedSuites + other.changedSuites,
                newTables + other.newTables,
                changedTables + other.changedTables,
                removedTables + other.removedTables,
                newRows + other.newRows,
                changedRows + other.changedRows,
                removedRows + other.removedRows,
                otherResults + other.otherResults,
                failing + other.failing);
    }

    /** One text for each count that is not zero, such as {@code 3 new rows}. */
    public List<String> texts() {
        return Stream.of(
                        counted(changedSuites, "changed suite"),
                        counted(newTables, "new table"),
                        counted(changedTables, "changed table"),
                        counted(removedTables, "removed table"),
                        counted(newRows, "new row"),
                        counted(changedRows, "changed row"),
                        counted(removedRows, "removed row"),
                        otherResults == 0 ? "" : counted(otherResults, "row") + " with another result before",
                        failing == 0 ? "" : counted(failing, "row") + " failing now")
                .filter(text -> !text.isEmpty())
                .toList();
    }

    private static String counted(int count, String thing) {
        return switch (count) {
            case 0 -> "";
            case 1 -> "1 " + thing;
            default -> count + " " + thing + "s";
        };
    }
}
