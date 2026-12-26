package org.tabletest.reporter.junit;

import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.tabletest.parser.Table;
import org.tabletest.parser.TableParser;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the report-write fixtures of tabletest-spec against the table document that the recorder
 * writes (SPEC 5.3 to 5.9). The Swift exporter runs the same fixtures, so a table and its results
 * give the same document from both.
 *
 * <p>A fixture states the test as data: the kind of each parameter, the roles each parameter
 * declares and the result of each test case. The test gives those to the functions that the
 * recorder calls with the facts of a JUnit run, renders the document as YAML and reads it back.
 */
class ReportWriteFixturesTest {

    private static final TableTestIdentity IDENTITY = new TableTestIdentity("fixture", "fixture", "Fixture", null);

    @TestFactory
    Stream<DynamicContainer> reportWriteFixtures() {
        return SpecFixtures.filesOf("report-write").stream().map(ReportWriteFixturesTest::container);
    }

    private static DynamicContainer container(Path file) {
        return DynamicContainer.dynamicContainer(
                file.getFileName().toString(),
                SpecFixtures.casesIn(file).stream().map(ReportWriteFixturesTest::test));
    }

    private static DynamicTest test(Map<String, Object> fixture) {
        return DynamicTest.dynamicTest(
                (String) fixture.get("name"),
                () -> assertThat(TableContent.of(writtenDocumentOf(fixture)))
                        .describedAs("rule %s", fixture.get("rule"))
                        .isEqualTo(TableContent.expectedBy(fixture)));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> writtenDocumentOf(Map<String, Object> fixture) {
        Table table = TableParser.parse(String.join("\n", (List<String>) fixture.get("input")));
        List<String> parameters = (List<String>) fixture.get("parameters");
        ExpandingColumns expandingColumns = JunitColumnRoleExtractor.expandingOf(
                table, parameters.stream().map("set"::equals).toList());
        List<RowResult> results = resultsOf(fixture);
        TableTestData data = TableTestDataFactory.create(
                table,
                IDENTITY,
                JunitColumnRoleExtractor.rolesOf(
                        table,
                        OptionalInt.empty(),
                        parameters.size(),
                        JunitColumnRoleExtractor.DEFAULT_EXPECTATION_PATTERN),
                declaredRolesOf(fixture, table.columnCount() - parameters.size()),
                expandingColumns,
                new RowRoles(table, results, expandingColumns),
                results);
        Load yaml = new Load(LoadSettings.builder().build());
        return (Map<String, Object>) yaml.loadFromString(new YamlRenderer().render(data));
    }

    @SuppressWarnings("unchecked")
    private static DeclaredColumnRoles declaredRolesOf(Map<String, Object> fixture, int unboundColumns) {
        List<List<String>> roles = (List<List<String>>) fixture.getOrDefault("roles", List.of());
        return new DeclaredColumnRoles(IntStream.range(0, roles.size())
                .filter(parameter -> !roles.get(parameter).isEmpty())
                .boxed()
                .collect(Collectors.toMap(parameter -> parameter + unboundColumns, roles::get)));
    }

    @SuppressWarnings("unchecked")
    private static List<RowResult> resultsOf(Map<String, Object> fixture) {
        List<Map<String, Object>> results = (List<Map<String, Object>>) fixture.getOrDefault("results", List.of());
        return IntStream.range(0, results.size())
                .mapToObj(index -> resultOf(index + 1, results.get(index)))
                .toList();
    }

    private static RowResult resultOf(int position, Map<String, Object> result) {
        ResultStatus status = statusOf((String) result.get("outcome"));
        return new RowResult(position, status, causeOf(status, result), (String) result.get("name"))
                .about(comparedCellOf(result));
    }

    /** The cell that the fixture gives for a result. The fixture does not test how the recorder finds it. */
    private static ComparedCell comparedCellOf(Map<String, Object> result) {
        return result.containsKey("expectedColumn")
                ? new ComparedCell(
                        ((Number) result.get("expectedColumn")).intValue(), valueOf(result.get("actualValue")))
                : null;
    }

    /** The cell value that a value tree of a fixture states (SPEC 5.5). */
    private static Object valueOf(Object tree) {
        if (!(tree instanceof Map<?, ?> collection)) {
            return tree;
        }
        if (collection.get("list") instanceof List<?> elements) {
            return elements.stream().map(ReportWriteFixturesTest::valueOf).collect(Collectors.toList());
        }
        if (collection.get("set") instanceof List<?> elements) {
            return elements.stream()
                    .map(ReportWriteFixturesTest::valueOf)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
        Map<Object, Object> map = new LinkedHashMap<>();
        ((List<?>) collection.get("map"))
                .forEach(pair -> map.put(((List<?>) pair).get(0), valueOf(((List<?>) pair).get(1))));
        return map;
    }

    /** The throwable that JUnit gives for a result: a known issue states its reason and wraps its failure. */
    private static Throwable causeOf(ResultStatus status, Map<String, Object> result) {
        String message = (String) result.get("message");
        if (message == null) {
            return null;
        }
        Throwable failure = result.containsKey("expected")
                ? new AssertionFailedError(message, result.get("expected"), result.get("actual"))
                : new AssertionError(message);
        return status == ResultStatus.KNOWN_ISSUE ? new TestAbortedException(message, failure) : failure;
    }

    private static ResultStatus statusOf(String outcome) {
        return Stream.of(ResultStatus.values())
                .filter(status -> status.token().equals(outcome))
                .findFirst()
                .orElseThrow();
    }

    /**
     * The keys of a table document that come from the table and its results, in the form that a
     * fixture states them: each cell value is a value tree, the roles of a cell have no order, and
     * a document with no results has an empty list of them.
     */
    private record TableContent(List<Cell> headers, List<List<Cell>> rows, List<Map<String, Object>> rowResults) {

        private record Cell(Object value, Set<String> roles) {}

        @SuppressWarnings("unchecked")
        static TableContent expectedBy(Map<String, Object> fixture) {
            Map<String, Object> expect = (Map<String, Object>) fixture.get("expect");
            return read(expect, value -> value);
        }

        static TableContent of(Map<String, Object> document) {
            return read(document, TableContent::valueTreeOf);
        }

        @SuppressWarnings("unchecked")
        private static TableContent read(Map<String, Object> document, ValueReader values) {
            List<Map<String, Object>> headers = (List<Map<String, Object>>) document.get("headers");
            List<List<Map<String, Object>>> rows = (List<List<Map<String, Object>>>) document.get("rows");
            return new TableContent(
                    cellsOf(headers, values),
                    rows.stream().map(row -> cellsOf(row, values)).toList(),
                    ((List<Map<String, Object>>) document.getOrDefault("rowResults", List.of()))
                            .stream().map(result -> rowResultOf(result, values)).toList());
        }

        /** A row result with the value that the code gave in the form of the fixture. */
        private static Map<String, Object> rowResultOf(Map<String, Object> result, ValueReader values) {
            Map<String, Object> read = new LinkedHashMap<>(result);
            read.computeIfPresent("actualValue", (key, value) -> values.read(value));
            return read;
        }

        @SuppressWarnings("unchecked")
        private static List<Cell> cellsOf(List<Map<String, Object>> cells, ValueReader values) {
            return cells.stream()
                    .map(cell -> new Cell(values.read(cell.get("value")), Set.copyOf((List<String>)
                            cell.getOrDefault("roles", List.of()))))
                    .toList();
        }

        /** The value tree of a cell value that the recorder wrote as YAML (SPEC 5.5). */
        private static Object valueTreeOf(Object value) {
            if (value instanceof Map<?, ?> map) {
                return Map.of(
                        "map",
                        map.entrySet().stream()
                                .map(entry -> pairOf(entry.getKey(), valueTreeOf(entry.getValue())))
                                .toList());
            }
            if (value instanceof Set<?> set) {
                return Map.of("set", set.stream().map(TableContent::valueTreeOf).toList());
            }
            if (value instanceof List<?> list) {
                return Map.of(
                        "list", list.stream().map(TableContent::valueTreeOf).toList());
            }
            return value;
        }

        /** A pair of a map entry. The value can be null, which {@code List.of} refuses. */
        private static List<Object> pairOf(Object key, Object value) {
            return Stream.of(key, value).collect(Collectors.toList());
        }

        private interface ValueReader {
            Object read(Object value);
        }
    }
}
