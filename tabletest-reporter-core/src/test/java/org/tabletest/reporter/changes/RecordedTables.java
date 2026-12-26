package org.tabletest.reporter.changes;

import org.tabletest.parser.Table;
import org.tabletest.parser.TableParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Builds the recorded table of a run from the lines of a table. The column {@code Trip} has the
 * scenario names, a header that ends with {@code ?} is an expectation, and a set in an input column
 * is a value set.
 */
final class RecordedTables {

    private static final String SCENARIO = "Trip";

    private RecordedTables() {}

    /** A table where every case passed. */
    static RecordedTable passed(List<String> lines) {
        Table table = TableParser.parse(String.join("\n", lines));
        return recorded(table, Collections.nCopies(casesIn(table), passedCase()));
    }

    /** A table with the result of each of its cases. */
    static RecordedTable withResults(List<String> lines, List<Map<String, Object>> results) {
        return recorded(TableParser.parse(String.join("\n", lines)), results);
    }

    private static RecordedTable recorded(Table table, List<Map<String, Object>> results) {
        return RecordedTable.parse(
                new RunTable(new TableId("org.example.FareTest", "chargesAFare", null), documentOf(table, results)));
    }

    /** The table document that a run writes when every case passed. */
    static Map<String, Object> passedDocument(List<String> lines) {
        Table table = TableParser.parse(String.join("\n", lines));
        return documentOf(table, Collections.nCopies(casesIn(table), passedCase()));
    }

    /** The table document that a run writes, with the result of each of its cases. */
    static Map<String, Object> document(List<String> lines, List<Map<String, Object>> results) {
        return documentOf(TableParser.parse(String.join("\n", lines)), results);
    }

    private static Map<String, Object> documentOf(Table table, List<Map<String, Object>> results) {
        List<String> headers = table.headers();
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("title", "Charges a fare");
        document.put(
                "headers",
                headers.stream().map(header -> cell(header, rolesOf(header))).toList());
        document.put(
                "rows",
                table.rows().stream().map(row -> rowOf(headers, row.values())).toList());
        document.put(
                "rowResults",
                IntStream.range(0, results.size())
                        .mapToObj(position -> numbered(position + 1, results.get(position)))
                        .toList());
        return document;
    }

    /** The cell value as a table writes it. */
    static String written(Object cell) {
        return cell instanceof Set<?> values
                ? values.stream().map(String::valueOf).collect(Collectors.joining(", ", "{", "}"))
                : String.valueOf(cell);
    }

    static Map<String, Object> passedCase() {
        return Map.of("passed", true, "status", "passed");
    }

    static Map<String, Object> skippedCase() {
        return Map.of("passed", false, "status", "skipped");
    }

    static Map<String, Object> failedCase(String message) {
        return Map.of("passed", false, "status", "failed", "errorMessage", message);
    }

    /** A failure with the texts of the two values that it compared, and no column. */
    static Map<String, Object> failedCase(String expected, String actual) {
        Map<String, Object> result =
                new LinkedHashMap<>(failedCase("expected: <" + expected + "> but was: <" + actual + ">"));
        result.put("expected", expected);
        result.put("actual", actual);
        return result;
    }

    /**
     * A failure that names the cell it is about.
     *
     * @param column the position of the column in the table, from 1
     * @param given  the value that the code gave in place of the cell
     */
    static Map<String, Object> failedCase(int column, Object given) {
        Map<String, Object> result = new LinkedHashMap<>(failedCase("the value of the cell", String.valueOf(given)));
        result.put("expectedColumn", column);
        result.put("actualValue", given);
        return result;
    }

    private static Map<String, Object> numbered(int rowIndex, Map<String, Object> result) {
        Map<String, Object> numbered = new LinkedHashMap<>(result);
        numbered.put("rowIndex", rowIndex);
        return numbered;
    }

    private static List<Map<String, Object>> rowOf(List<String> headers, List<Object> row) {
        return IntStream.range(0, row.size())
                .mapToObj(column -> cell(row.get(column), cellRolesOf(headers.get(column), row.get(column))))
                .toList();
    }

    private static Map<String, Object> cell(Object value, List<String> roles) {
        Map<String, Object> cell = new LinkedHashMap<>();
        cell.put("value", value);
        cell.put("roles", roles);
        return cell;
    }

    private static List<String> cellRolesOf(String header, Object value) {
        List<String> roles = new ArrayList<>(rolesOf(header));
        if (roles.isEmpty() && value instanceof Set<?>) {
            roles.add("value-set");
        }
        return roles;
    }

    private static List<String> rolesOf(String header) {
        if (header.equals(SCENARIO)) {
            return List.of("scenario");
        }
        return header.endsWith("?") ? List.of("expectation") : List.of();
    }

    private static int casesIn(Table table) {
        return table.rows().stream()
                .mapToInt(row -> IntStream.range(0, table.columnCount())
                        .filter(column -> cellRolesOf(table.header(column), row.value(column))
                                .contains("value-set"))
                        .map(column -> ((Set<?>) row.value(column)).size())
                        .reduce(1, (cases, values) -> cases * values))
                .sum();
    }
}
