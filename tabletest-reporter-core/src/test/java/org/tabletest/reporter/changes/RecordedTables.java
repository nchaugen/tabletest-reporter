package org.tabletest.reporter.changes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Builds the recorded table of a run from headers, rows and results as a test table writes them. A
 * header {@code Scenario} is the scenario column, a header that ends with {@code ?} is an
 * expectation, and a set in an input column is a value set.
 */
final class RecordedTables {

    private RecordedTables() {}

    /** A table where every case passed. */
    static RecordedTable passed(List<String> headers, List<List<Object>> rows) {
        return parse(
                headers,
                rows,
                IntStream.range(0, casesIn(headers, rows))
                        .mapToObj(position -> passedCase())
                        .toList());
    }

    static RecordedTable parse(List<String> headers, List<List<Object>> rows, List<Map<String, Object>> results) {
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("methodName", "chargesAFare");
        document.put("title", "Charges a fare");
        document.put(
                "headers",
                headers.stream().map(header -> cell(header, rolesOf(header))).toList());
        document.put("rows", rows.stream().map(row -> rowOf(headers, row)).toList());
        document.put(
                "rowResults",
                IntStream.range(0, results.size())
                        .mapToObj(position -> numbered(position + 1, results.get(position)))
                        .toList());
        return RecordedTable.parse("org.example.FareTest", document);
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

    static Map<String, Object> failedCase(String expected, String actual) {
        Map<String, Object> result =
                new LinkedHashMap<>(failedCase("expected: <" + expected + "> but was: <" + actual + ">"));
        result.put("expected", expected);
        result.put("actual", actual);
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
        if (header.equals("Scenario")) {
            return List.of("scenario");
        }
        return header.endsWith("?") ? List.of("expectation") : List.of();
    }

    private static int casesIn(List<String> headers, List<List<Object>> rows) {
        return rows.stream()
                .mapToInt(row -> IntStream.range(0, row.size())
                        .filter(column -> cellRolesOf(headers.get(column), row.get(column))
                                .contains("value-set"))
                        .map(column -> ((Set<?>) row.get(column)).size())
                        .reduce(1, (cases, values) -> cases * values))
                .sum();
    }
}
