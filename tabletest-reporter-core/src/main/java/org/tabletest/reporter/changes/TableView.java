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

import org.tabletest.reporter.changes.TableChange.ComparedRow;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Shapes the change of one table into the values that a template draws. The headers and cells keep
 * the roles of the table document, so they look as on the page of the table.
 */
final class TableView {

    private final TableChange change;
    private final List<Map<?, ?>> headers;
    private final List<List<Map<?, ?>>> documentRows;

    /**
     * @param document the document of the table now, or of the table before where it was removed
     */
    TableView(TableChange change, Map<String, Object> document) {
        this.change = change;
        this.headers = mapsIn(document.get("headers"));
        this.documentRows =
                ((List<?>) document.get("rows")).stream().map(TableView::mapsIn).toList();
    }

    ChangeCount count() {
        return new ChangeCount(
                0,
                change.change() == Change.NEW ? 1 : 0,
                change.change() == Change.CHANGED ? 1 : 0,
                change.change() == Change.REMOVED ? 1 : 0,
                rowsThat(row -> row.row().change() == Change.NEW),
                rowsThat(row -> row.row().change() == Change.CHANGED),
                change.change() == Change.REMOVED
                        ? 0
                        : rowsThat(row -> row.row().change() == Change.REMOVED),
                rowsThat(row -> row.isNews() && row.oldResults().stream().anyMatch(OldResultNotes::isAnotherValue)),
                (int) IntStream.range(0, change.rows().size())
                        .filter(position -> change.rows().get(position).isNews())
                        .filter(position -> "failed".equals(statusOf(position)))
                        .count());
    }

    private int rowsThat(Predicate<ComparedRow> condition) {
        return (int) change.rows().stream().filter(condition).count();
    }

    Map<String, Object> toModel() {
        Map<String, Object> model = new HashMap<>();
        model.put("change", nameOf(change.change()));
        model.put("title", tableShown().title());
        model.put("titleBefore", titleBefore());
        model.put("headers", headerModels());
        model.put("description", change.description().orElse(null));
        model.put("showsOldResults", showsOldResults());
        model.put("removedColumns", removedColumns());
        model.put("columnsMoved", areColumnsMoved());
        model.put(
                "rows",
                IntStream.range(0, change.rows().size())
                        .mapToObj(this::rowModel)
                        .toList());
        model.put("marked", hasMarks());
        model.put("folded", rowsThat(row -> !row.isNews()));
        return model;
    }

    /** A new table without an old result says so by its mark, and a removed table has no rows now. */
    private boolean showsOldResults() {
        return change.change() != Change.REMOVED && (change.change() != Change.NEW || change.hasOldResults());
    }

    /** The title marks a new or a removed table, so its rows need marks only for their outcome now. */
    private boolean hasMarks() {
        return change.change() == Change.CHANGED
                || change.change() == Change.UNCHANGED
                || IntStream.range(0, change.rows().size()).anyMatch(position -> statusOf(position) != null);
    }

    private RecordedTable tableShown() {
        return change.now().or(change::before).orElseThrow();
    }

    private String titleBefore() {
        return change.before()
                .map(RecordedTable::title)
                .filter(title -> !title.equals(tableShown().title()))
                .orElse(null);
    }

    private List<Map<String, Object>> headerModels() {
        List<OptionalInt> sources = change.before()
                .map(before -> ColumnPairs.of(before.columns(), tableShown().columns()))
                .orElse(List.of());
        return IntStream.range(0, headers.size())
                .mapToObj(position -> {
                    Map<String, Object> model = copyOf(headers.get(position));
                    boolean added = !sources.isEmpty() && sources.get(position).isEmpty();
                    model.put("added", added);
                    if (!sources.isEmpty() && !added) {
                        String before = change.before()
                                .orElseThrow()
                                .columns()
                                .get(sources.get(position).getAsInt())
                                .header();
                        model.put("before", before.equals(String.valueOf(model.get("value"))) ? null : before);
                    }
                    return model;
                })
                .toList();
    }

    /** Whether the columns that both tables have stand in another order now. */
    private boolean areColumnsMoved() {
        List<Integer> sources = change
                .before()
                .map(before -> ColumnPairs.of(before.columns(), tableShown().columns()))
                .orElse(List.of())
                .stream()
                .filter(OptionalInt::isPresent)
                .map(OptionalInt::getAsInt)
                .toList();
        return !sources.equals(sources.stream().sorted().toList());
    }

    private List<String> removedColumns() {
        if (change.before().isEmpty() || change.now().isEmpty()) {
            return List.of();
        }
        List<Column> columnsBefore = change.before().get().columns();
        List<OptionalInt> sources =
                ColumnPairs.of(columnsBefore, change.now().get().columns());
        return IntStream.range(0, columnsBefore.size())
                .filter(position -> !sources.contains(OptionalInt.of(position)))
                .mapToObj(position -> columnsBefore.get(position).header())
                .toList();
    }

    private Map<String, Object> rowModel(int position) {
        ComparedRow row = change.rows().get(position);
        Map<String, Object> model = new HashMap<>();
        model.put("change", nameOf(row.row().change()));
        model.put("news", row.isNews());
        model.put("status", statusOf(position));
        model.put(
                "cells",
                IntStream.range(0, headers.size())
                        .mapToObj(column -> cellModel(row, position, column))
                        .toList());
        model.put("old", row.isNews() && row.row().now().isPresent() ? oldModels(row) : List.of());
        return model;
    }

    /** The rows of the change come in the order of the document, with the removed rows after them. */
    private Optional<List<Map<?, ?>>> documentRow(int position) {
        return position < documentRows.size() ? Optional.of(documentRows.get(position)) : Optional.empty();
    }

    /** The outcome of the row now, where it does not simply hold. */
    private String statusOf(int position) {
        List<Map<?, ?>> cells =
                change.now().isEmpty() ? List.of() : documentRow(position).orElse(List.of());
        return List.of("failed", "known-issue", "skipped").stream()
                .filter(status -> cells.stream()
                        .anyMatch(cell -> cell.get("roles") instanceof List<?> roles && roles.contains(status)))
                .findFirst()
                .orElse(null);
    }

    private Map<String, Object> cellModel(ComparedRow row, int position, int column) {
        Optional<Object> before =
                row.row().before().map(old -> nullable(old.cells().get(column)));
        Optional<Object> now =
                row.row().now().map(current -> nullable(current.cells().get(column)));
        Map<String, Object> model = copyOf(
                documentRow(position).<Map<?, ?>>map(cells -> cells.get(column)).orElse(headers.get(column)));
        Object shown = now.or(() -> before).orElse(ABSENT);
        model.put("value", shown == ABSENT || shown == RecordedTable.NO_CELL ? null : shown);
        boolean edited = before.isPresent() && now.isPresent() && !before.get().equals(now.get());
        boolean added = edited && before.get() == RecordedTable.NO_CELL;
        List<Map<String, Object>> members = row.row()
                .now()
                .filter(current -> OldResultNotes.valueSetsIn(current).contains(column))
                .map(current -> memberModels(row, current, column, added ? Optional.empty() : before))
                .orElse(List.of());
        model.put("members", members);
        model.put("added", added);
        model.put("edited", edited && !added && (members.isEmpty() || !(before.get() instanceof Set<?>)));
        model.put(
                "items",
                (edited || added) && members.isEmpty()
                        ? itemModels(shown, added || before.get() == ABSENT ? List.of() : before.get())
                        : List.of());
        model.put("before", edited && !added && before.get() != ABSENT ? before.get() : null);
        return model;
    }

    /** The items of a list, set or map, with a mark on those that the value before did not have. */
    private static List<Map<String, Object>> itemModels(Object now, Object before) {
        if (now instanceof Map<?, ?> map) {
            Map<?, ?> earlier = before instanceof Map<?, ?> old ? old : Map.of();
            return map.entrySet().stream()
                    .map(entry -> itemModel(
                            entry.getKey(),
                            entry.getValue(),
                            !earlier.containsKey(entry.getKey())
                                    || !Objects.equals(earlier.get(entry.getKey()), entry.getValue())))
                    .toList();
        }
        List<?> earlier = before instanceof Collection<?> old ? List.copyOf(old) : List.of(before);
        if (now instanceof Set<?> set) {
            return set.stream()
                    .map(value -> itemModel(null, value, !earlier.contains(value)))
                    .toList();
        }
        if (now instanceof List<?> list) {
            List<Optional<Integer>> kept = OrderedPairs.of(earlier, list);
            return IntStream.range(0, list.size())
                    .mapToObj(position -> itemModel(null, list.get(position), !kept.contains(Optional.of(position))))
                    .toList();
        }
        return List.of();
    }

    private static Map<String, Object> itemModel(Object key, Object value, boolean added) {
        Map<String, Object> model = new HashMap<>();
        model.put("key", key);
        model.put("value", value);
        model.put("added", added);
        return model;
    }

    /** The values of a value set: which of them are new, which are gone, and for which the old code gave another result. */
    private List<Map<String, Object>> memberModels(
            ComparedRow row, RecordedRow current, int column, Optional<Object> before) {
        Set<?> now = (Set<?>) current.cells().get(column);
        Set<Object> earlier = before.filter(Set.class::isInstance)
                .<Set<Object>>map(values -> new LinkedHashSet<>((Set<?>) values))
                .orElse(new LinkedHashSet<>());
        boolean comparable = !earlier.isEmpty();
        Set<Object> all = new LinkedHashSet<>(now);
        all.addAll(earlier);
        return all.stream()
                .map(value -> {
                    Map<String, Object> model = new HashMap<>();
                    model.put("value", value);
                    model.put("added", comparable && !earlier.contains(value));
                    model.put("removed", !now.contains(value));
                    model.put("wrong", gaveAnotherResult(row, current, column, value));
                    return model;
                })
                .toList();
    }

    private static boolean gaveAnotherResult(ComparedRow row, RecordedRow current, int column, Object value) {
        return row.isNews()
                && IntStream.range(0, row.oldResults().size())
                        .filter(position -> Objects.equals(
                                current.cases().get(position).values().get(column), value))
                        .anyMatch(position ->
                                OldResultNotes.isAnotherValue(row.oldResults().get(position)));
    }

    private List<Map<String, Object>> oldModels(ComparedRow row) {
        RecordedRow now = row.row().now().orElseThrow();
        return OldResultNotes.of(now, row.oldResults()).notes().stream()
                .map(note -> {
                    Map<String, Object> model = new HashMap<>(resultModel(note.result(), now));
                    model.put("cases", note.cases());
                    return model;
                })
                .toList();
    }

    private Map<String, Object> resultModel(OldResult result, RecordedRow now) {
        return switch (result) {
            case OldResult.Same same -> Map.of("kind", "same");
            case OldResult.NotRecorded notRecorded -> Map.of("kind", "not-recorded");
            case OldResult.Failed failed ->
                Map.of(
                        "kind",
                        "failed",
                        "message",
                        failed.message() == null ? "" : failed.message().strip());
            case OldResult.Gave gave ->
                Map.of(
                        "kind",
                        "gave",
                        "values",
                        gave.values().entrySet().stream()
                                .map(value -> givenModel(value.getKey(), value.getValue(), now))
                                .toList());
        };
    }

    /**
     * A value that the old code gave. It needs no column name when its column is the only expected
     * column of the table. A failure can name any column, also one without the expectation role.
     */
    private Map<String, Object> givenModel(int column, Object given, RecordedRow now) {
        List<Column> columns = tableShown().columns();
        boolean theOnlyExpectation = columns.get(column).isExpectation()
                && columns.stream().filter(Column::isExpectation).count() == 1;
        Map<String, Object> model = new HashMap<>();
        model.put("column", theOnlyExpectation ? null : columns.get(column).header());
        model.put("value", given);
        model.put("roles", headers.get(column).get("roles"));
        model.put(
                "lines",
                given instanceof List<?> old && now.cells().get(column) instanceof List<?> expected && isLines(column)
                        ? MarkedText.of(textsOf(old), textsOf(expected)).toModel()
                        : null);
        return model;
    }

    private boolean isLines(int column) {
        return headers.get(column).get("roles") instanceof List<?> roles && roles.contains("lines");
    }

    private static List<String> textsOf(List<?> values) {
        return values.stream().map(String::valueOf).toList();
    }

    /** Stands for a blank cell where an absent row is something else. */
    private static final Object ABSENT = new Object();

    private static Object nullable(Object value) {
        return value == null ? ABSENT : value;
    }

    private static String nameOf(Change change) {
        return change.name().toLowerCase(Locale.ROOT);
    }

    private static Map<String, Object> copyOf(Map<?, ?> cell) {
        Map<String, Object> copy = new HashMap<>();
        cell.forEach((key, value) -> copy.put(String.valueOf(key), value));
        return copy;
    }

    private static List<Map<?, ?>> mapsIn(Object list) {
        return list instanceof List<?> items
                ? items.stream().<Map<?, ?>>map(item -> (Map<?, ?>) item).toList()
                : List.of();
    }
}
