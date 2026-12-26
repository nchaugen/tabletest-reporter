package org.tabletest.reporter.junit;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.platform.engine.OutputDirectoryCreator;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.testkit.engine.EngineExecutionResults;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.tabletest.junit.Scenario;
import org.tabletest.junit.TableTest;

import java.io.IOException;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/**
 * Checks result publication for concurrent methods and out-of-order invocations.
 * These integration fixtures stay out of the living spec.
 */
@Execution(ExecutionMode.SAME_THREAD)
@Timeout(30)
class TableTestExecutionTest {

    @TempDir
    Path output;

    @Test
    void publishesEveryConcurrentRowAndMethodExactlyOnce() throws IOException {
        ConcurrentTables.started = new CountDownLatch(4);
        ConcurrentTables.executed = new ConcurrentLinkedQueue<>();

        EngineExecutionResults results = execute(ConcurrentTables.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(4).succeeded(4).failed(0));
        results.containerEvents().assertStatistics(stats -> stats.failed(0));
        assertThat(ConcurrentTables.executed)
                .containsExactlyInAnyOrder("First row", "Second row", "Third row", "Fourth row");
        assertThat(documents()).hasSize(3);
        assertThat(entries(classDocument(), "tableTests"))
                .extracting(entry -> entry.get("methodName"))
                .containsExactlyInAnyOrder("firstTable", "secondTable");
        assertResults(tableDocument("firstTable"), tuple(1, "[1] First row", true), tuple(2, "[2] Second row", true));
        assertResults(tableDocument("secondTable"), tuple(1, "[1] Third row", true), tuple(2, "[2] Fourth row", true));
        assertRowRoles(tableDocument("firstTable"), "passed", "passed");
        assertRowRoles(tableDocument("secondTable"), "passed", "passed");
    }

    @Test
    void attributesExpandedResultsAfterOutOfOrderCompletion() throws IOException {
        ExpandedTable.completion = new CompletionOrder(3);

        EngineExecutionResults results = execute(ExpandedTable.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(2).failed(1));
        results.containerEvents().assertStatistics(stats -> stats.failed(0));
        assertThat(ExpandedTable.completion.recorded).containsExactly(3, 2, 1);
        Map<String, Object> table = tableDocument("expandedValues");
        assertResults(
                table,
                tuple(1, "[1] Expanded (Value = 1)", true),
                tuple(2, "[2] Expanded (Value = 2)", false),
                tuple(3, "[3] Control", true));
        assertRowRoles(table, "failed", "passed");
        assertThat(documents()).hasSize(2);
    }

    @Test
    void marksTheRowsOfATableWithNoScenarioColumn() throws IOException {
        EngineExecutionResults results = execute(NoScenarioColumn.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(6).succeeded(5).failed(1));
        Map<String, Object> table = tableDocument("sumsWithinTheLimit");
        assertRowRoles(table, "passed", "failed", "passed");
    }

    @Test
    void marksTheRowsOfATableWithAWholeSetInOneCase() throws IOException {
        EngineExecutionResults results = execute(WholeSetInOneCase.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(2).failed(1));
        assertRowRoles(tableDocument("countsTheMembers"), "passed", "failed", "passed");
    }

    /** `{0xF, 15}` holds one number, so the table has fewer cases than its cells show. */
    @Test
    void givesNoStatusFromAValueSetThatRunsFewerCasesThanItShows() throws IOException {
        EngineExecutionResults results = execute(TwoSpellingsOfOneValue.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(2).failed(1));
        assertRowRoles(tableDocument("isEven"), "passed", null, null);
    }

    @Test
    void recordsAnAbortedCaseAsSkipped() throws IOException {
        EngineExecutionResults results = execute(AbortedCase.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(2).succeeded(1).aborted(1));
        Map<String, Object> table = tableDocument("runsOnlyWhenSupported");
        assertRowRoles(table, "passed", "skipped");
        assertThat(entries(table, "rowResults"))
                .extracting(
                        result -> result.get("rowIndex"),
                        result -> result.get("passed"),
                        result -> result.get("status"),
                        result -> result.get("errorMessage"))
                .containsExactlyInAnyOrder(
                        tuple(1, true, "passed", null),
                        tuple(2, false, "skipped", "Assumption failed: No support for tape"));
    }

    @Test
    void publishesADisabledTableWithEveryCaseSkipped() throws IOException {
        EngineExecutionResults results = execute(DisabledTables.class);

        results.testEvents().assertStatistics(stats -> stats.started(1).succeeded(1));
        Map<String, Object> table = tableDocument("roundsADose");
        assertRowRoles(table, "skipped", "skipped");
        assertThat(entries(table, "rowResults"))
                .extracting(
                        result -> result.get("rowIndex"),
                        result -> result.get("status"),
                        result -> result.get("displayName"),
                        result -> result.get("errorMessage"))
                .containsExactlyInAnyOrder(
                        tuple(1, "skipped", "[1] Below a half", "Waits for the new sizes"),
                        tuple(2, "skipped", "[2] Below a half", "Waits for the new sizes"),
                        tuple(3, "skipped", "[3] At a half", "Waits for the new sizes"));
        assertRowRoles(tableDocument("runs"), "passed");
    }

    @Test
    void publishesADisabledTableWithoutAReason() throws IOException {
        execute(DisabledTables.class);

        assertThat(entries(tableDocument("hasNoReason"), "rowResults"))
                .extracting(
                        result -> result.get("status"),
                        result -> result.get("displayName"),
                        result -> result.get("errorMessage"))
                .containsExactly(tuple("skipped", "[1]", null));
    }

    @Test
    void publishesAClassWithOnlyADisabledTable() throws IOException {
        execute(OnlyADisabledTable.class);

        assertRowRoles(tableDocument("waits"), "skipped");
    }

    /** A user can disable a method because its table is wrong. The other tables are still published. */
    @Test
    void leavesOutADisabledTableThatDoesNotParse() throws IOException {
        execute(DisabledTableThatDoesNotParse.class);

        assertThat(documents()).noneMatch(document -> "isBroken".equals(document.get("methodName")));
        assertRowRoles(tableDocument("runs"), "passed");
    }

    @Test
    void recordsACaseThatAConditionDisablesAsSkipped() throws IOException {
        execute(DisabledCase.class);

        Map<String, Object> table = tableDocument("runsTheFirstCase");
        assertRowRoles(table, "passed", "skipped");
        assertThat(entries(table, "rowResults"))
                .extracting(
                        result -> result.get("rowIndex"),
                        result -> result.get("status"),
                        result -> result.get("errorMessage"))
                .containsExactlyInAnyOrder(tuple(1, "passed", null), tuple(2, "skipped", "Only the first case runs"));
    }

    @Test
    void recordsAFailingCaseOfAMarkedRowAsAKnownIssue() throws IOException {
        EngineExecutionResults results = execute(MarkedRow.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(2).succeeded(1).aborted(1));
        Map<String, Object> table = tableDocument("roundsToTheNearestTen");
        assertRowRoles(table, "passed", "known-issue");
        assertThat(entries(table, "rowResults"))
                .extracting(
                        result -> result.get("rowIndex"),
                        result -> result.get("passed"),
                        result -> result.get("status"),
                        result -> result.get("errorMessage"),
                        result -> result.get("expected"),
                        result -> result.get("actual"))
                .containsExactlyInAnyOrder(
                        tuple(1, true, "passed", null, null, null),
                        tuple(2, false, "known-issue", "a five rounds down", "20", "10"));
    }

    @Test
    void marksTheRowsOfATableAboveAnotherCaseSource() throws IOException {
        EngineExecutionResults results = execute(TableAboveAnotherSource.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(4).succeeded(3).failed(1));
        assertRowRoles(tableDocument("doubles"), "failed", "passed");
    }

    @Test
    void givesNoStatusToTheRowsOfATableBelowAnotherCaseSource() throws IOException {
        EngineExecutionResults results = execute(TableBelowAnotherSource.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(4).succeeded(3).failed(1));
        Map<String, Object> table = tableDocument("doubles");
        assertNoRowRoles(table);
        assertThat(entries(table, "rowResults")).hasSize(4);
    }

    @Test
    void givesNoStatusToTheRowsOfATableBelowADeprecatedTable() throws IOException {
        EngineExecutionResults results = execute(TableBelowDeprecatedTable.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(2).failed(1));
        assertNoRowRoles(tableDocument("doubles"));
    }

    /** `{0xF, 15}` holds one number. The runner states the row of each case, so no row lacks its status. */
    @Test
    void marksTheRowsBelowAValueSetWhenTheRunnerStatesTheRows() throws IOException {
        EngineExecutionResults results = execute(StatedTwoSpellingsOfOneValue.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(2).failed(1));
        assertRowRoles(tableDocument("isEven"), "passed", "passed", "failed");
    }

    @Test
    void marksTheRowsBelowADeprecatedTableWhenTheRunnerStatesTheRows() throws IOException {
        EngineExecutionResults results = execute(StatedTableBelowDeprecatedTable.class);

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(2).failed(1));
        Map<String, Object> table = tableDocument("doubles");
        assertRowRoles(table, "failed", "passed");
        assertThat(entries(table, "rowResults"))
                .filteredOn(result -> result.get("rowIndex").equals(2))
                .extracting(result -> result.get("expectedColumn"), result -> result.get("actualValue"))
                .containsExactly(tuple(2, "2"));
    }

    private EngineExecutionResults execute(Class<?> fixture) {
        return EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(fixture))
                .enableImplicitConfigurationParameters(false)
                .configurationParameter("junit.jupiter.execution.parallel.enabled", "true")
                .configurationParameter("junit.jupiter.execution.parallel.config.strategy", "fixed")
                .configurationParameter("junit.jupiter.execution.parallel.config.fixed.parallelism", "4")
                .configurationParameter("junit.jupiter.execution.parallel.config.fixed.max-pool-size", "16")
                .outputDirectoryCreator(new OutputDirectoryCreator() {
                    @Override
                    public Path getRootDirectory() {
                        return output;
                    }

                    @Override
                    public Path createOutputDirectory(TestDescriptor descriptor) {
                        return output;
                    }
                })
                .execute();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> documents() throws IOException {
        List<Map<String, Object>> documents = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(output)) {
            for (Path path : paths.filter(file -> file.getFileName().toString().endsWith(".yaml"))
                    .toList()) {
                Load loader = new Load(LoadSettings.builder().build());
                documents.add((Map<String, Object>) loader.loadFromString(Files.readString(path)));
            }
        }
        return documents;
    }

    private Map<String, Object> tableDocument(String method) throws IOException {
        List<Map<String, Object>> tables = documents().stream()
                .filter(document -> method.equals(document.get("methodName")))
                .toList();
        assertThat(tables).as("Published table for %s", method).hasSize(1);
        return tables.get(0);
    }

    private Map<String, Object> classDocument() throws IOException {
        List<Map<String, Object>> classes = documents().stream()
                .filter(document -> document.containsKey("className"))
                .toList();
        assertThat(classes).as("Published test class").hasSize(1);
        return classes.get(0);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> entries(Map<String, Object> document, String key) {
        return (List<Map<String, Object>>) document.get(key);
    }

    private static void assertResults(Map<String, Object> table, org.assertj.core.groups.Tuple... expected) {
        assertThat(entries(table, "rowResults"))
                .extracting(
                        result -> result.get("rowIndex"),
                        result -> result.get("displayName"),
                        result -> result.get("passed"))
                .containsExactlyInAnyOrder(expected);
    }

    @SuppressWarnings("unchecked")
    private static void assertNoRowRoles(Map<String, Object> table) {
        List<List<Map<String, Object>>> rows = (List<List<Map<String, Object>>>) table.get("rows");
        assertThat(rows)
                .isNotEmpty()
                .allSatisfy(row -> assertThat(row)
                        .allSatisfy(cell -> assertThat((List<String>) cell.getOrDefault("roles", List.of()))
                                .doesNotContain("passed", "failed", "known-issue", "skipped")));
    }

    @SuppressWarnings("unchecked")
    private static void assertRowRoles(Map<String, Object> table, String... expected) {
        List<List<Map<String, Object>>> rows = (List<List<Map<String, Object>>>) table.get("rows");
        assertThat(rows).hasSize(expected.length);
        IntStream.range(0, expected.length)
                .forEach(index -> rows.get(index).forEach(cell -> {
                    List<String> roles = (List<String>) cell.getOrDefault("roles", List.of());
                    assertThat(roles.stream()
                                    .filter(role -> List.of("passed", "failed", "known-issue", "skipped")
                                            .contains(role)))
                            .containsExactlyElementsOf(
                                    Stream.ofNullable(expected[index]).toList());
                }));
    }

    private static void await(CountDownLatch latch, String message) throws InterruptedException {
        ForkJoinPool.managedBlock(new ForkJoinPool.ManagedBlocker() {
            @Override
            public boolean isReleasable() {
                return latch.getCount() == 0;
            }

            @Override
            public boolean block() throws InterruptedException {
                assertTrue(latch.await(10, TimeUnit.SECONDS), message);
                return true;
            }
        });
    }

    /** Releases both tables only after all four invocations have started. */
    @Execution(ExecutionMode.CONCURRENT)
    @ExtendWith(TableTestPublisher.class)
    public static class ConcurrentTables {
        static CountDownLatch started;
        static ConcurrentLinkedQueue<String> executed;

        @TableTest("""
            Scenario   | Value | Value?
            First row  | 1     | 1
            Second row | 2     | 2
            """)
        void firstTable(@Scenario String scenario, int value, int expected) throws InterruptedException {
            runRow(scenario, value, expected);
        }

        @TableTest("""
            Scenario   | Value | Value?
            Third row  | 3     | 3
            Fourth row | 4     | 4
            """)
        void secondTable(@Scenario String scenario, int value, int expected) throws InterruptedException {
            runRow(scenario, value, expected);
        }

        private static void runRow(String scenario, int value, int expected) throws InterruptedException {
            started.countDown();
            await(started, "Both tables must execute their rows concurrently");
            executed.add(scenario);
            assertEquals(expected, value);
        }
    }

    /** An assumption that does not hold aborts the case of the second row. */
    @ExtendWith(TableTestPublisher.class)
    public static class AbortedCase {

        @TableTest("""
            Medium | Supported
            disk   | true
            tape   | false
            """)
        void runsOnlyWhenSupported(String medium, boolean supported) {
            assumeTrue(supported, "No support for " + medium);
        }
    }

    @ExtendWith(TableTestPublisher.class)
    public static class DisabledTables {

        @Disabled("Waits for the new sizes")
        @TableTest("""
            Scenario     | Dose       | Tablet?
            Below a half | {201, 249} | 200
            At a half    | 250        | 300
            """)
        void roundsADose(int dose, int tablet) {}

        @Disabled
        @TableTest("""
            Dose | Refused?
            4001 | true
            """)
        void hasNoReason(int dose, boolean refused) {}

        @TableTest("""
            Dose | Refused?
            4000 | false
            """)
        void runs(int dose, boolean refused) {}
    }

    @ExtendWith(TableTestPublisher.class)
    public static class OnlyADisabledTable {

        @Disabled("Waits for the new sizes")
        @TableTest("""
            Dose | Refused?
            4001 | true
            """)
        void waits(int dose, boolean refused) {}
    }

    @ExtendWith(TableTestPublisher.class)
    public static class DisabledTableThatDoesNotParse {

        @Disabled("The list has no end")
        @TableTest("""
            Doses   | Total?
            [1, 2   | 3
            """)
        void isBroken(List<Integer> doses, int total) {}

        @TableTest("""
            Dose | Refused?
            4000 | false
            """)
        void runs(int dose, boolean refused) {}
    }

    @ExtendWith({TableTestPublisher.class, OnlyFirstCase.class})
    public static class DisabledCase {

        @TableTest("""
            Dose | Refused?
            4000 | false
            4001 | true
            """)
        void runsTheFirstCase(int dose, boolean refused) {}
    }

    public static class OnlyFirstCase implements ExecutionCondition {

        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            return context.getUniqueId().endsWith("invocation:#2]")
                    ? ConditionEvaluationResult.disabled("Only the first case runs")
                    : ConditionEvaluationResult.enabled(null);
        }
    }

    /** The second row fails and is marked as a known issue. */
    @ExtendWith(TableTestPublisher.class)
    public static class MarkedRow {

        @TableTest("""
            Value | Rounded?
            12    | 10
            // @known-issue: a five rounds down
            15    | 20
            """)
        void roundsToTheNearestTen(int value, int rounded) {
            assertEquals(rounded, value / 10 * 10);
        }
    }

    /** The first row fails. The cases of the method source come after the rows and pass. */
    @ExtendWith(TableTestPublisher.class)
    public static class TableAboveAnotherSource {

        @TableTest("""
            Value | Doubled?
            1     | 3
            2     | 4
            """)
        @MethodSource("cases")
        void doubles(int value, int doubled) {
            assertEquals(doubled, value * 2);
        }

        static Stream<Arguments> cases() {
            return Stream.of(Arguments.of(10, 20), Arguments.of(20, 40));
        }
    }

    /** The report shows the table of the new annotation. Its first row fails, as the second case. */
    @SuppressWarnings("deprecation")
    @ExtendWith(TableTestPublisher.class)
    public static class TableBelowDeprecatedTable {

        @io.github.nchaugen.tabletest.junit.TableTest("""
            Value | Doubled?
            10    | 20
            """)
        @TableTest("""
            Value | Doubled?
            1     | 3
            2     | 4
            """)
        void doubles(int value, int doubled) {
            assertEquals(doubled, value * 2);
        }
    }

    /** The first row fails. The cases of the method source come before the rows and pass. */
    @ExtendWith(TableTestPublisher.class)
    public static class TableBelowAnotherSource {

        @MethodSource("cases")
        @TableTest("""
            Value | Doubled?
            1     | 3
            2     | 4
            """)
        void doubles(int value, int doubled) {
            assertEquals(doubled, value * 2);
        }

        static Stream<Arguments> cases() {
            return Stream.of(Arguments.of(10, 20), Arguments.of(20, 40));
        }
    }

    /** An Object parameter takes the whole set, so each row is one case. The second row fails. */
    @ExtendWith(TableTestPublisher.class)
    public static class WholeSetInOneCase {

        @TableTest("""
            Members   | Count?
            {1, 2}    | 2
            {1, 2, 3} | 4
            {1}       | 1
            """)
        void countsTheMembers(Object members, int count) {
            assertEquals(count, ((Set<?>) members).size());
        }
    }

    /** The second row is one case, and the third row fails. */
    @ExtendWith(TableTestPublisher.class)
    public static class TwoSpellingsOfOneValue {

        @TableTest("""
            Value     | Is Even?
            2         | true
            {0xF, 15} | false
            4         | false
            """)
        void isEven(int value, boolean expected) {
            assertEquals(expected, value % 2 == 0);
        }
    }

    /**
     * The row that the runner states for each test case of a method, in the order of the cases. 0 is
     * a case with no stated row.
     */
    @Retention(RetentionPolicy.RUNTIME)
    @interface RowOfEachCase {
        int[] value();
    }

    /**
     * States the row of each test case as {@code tabletest-junit} does from 1.4.0: the row, and the
     * number of cases of the row, each an {@code Integer} in the store of the test method. This
     * module builds against an older version, which states none.
     */
    public static class StatesRows implements BeforeEachCallback {

        @Override
        public void beforeEach(ExtensionContext context) {
            int[] rows = context.getRequiredTestMethod()
                    .getAnnotation(RowOfEachCase.class)
                    .value();
            int number = Integer.parseInt(UniqueId.parse(context.getUniqueId())
                    .getLastSegment()
                    .getValue()
                    .substring(1));
            int row = rows[number - 1];
            if (row > 0) {
                ExtensionContext.Store store =
                        context.getParent().orElseThrow().getStore(ExtensionContext.Namespace.create("org.tabletest"));
                store.put("row:" + number, row);
                store.put("row-cases:" + number, (int)
                        IntStream.of(rows).filter(other -> other == row).count());
            }
        }
    }

    /** The second row is one case, and the third row fails. */
    @ExtendWith({TableTestPublisher.class, StatesRows.class})
    public static class StatedTwoSpellingsOfOneValue {

        @RowOfEachCase({1, 2, 3})
        @TableTest("""
            Value     | Is Even?
            2         | true
            {0xF, 15} | false
            4         | false
            """)
        void isEven(int value, boolean expected) {
            assertEquals(expected, value % 2 == 0);
        }
    }

    /** The report shows the table of the new annotation. Its first row fails, as the second case. */
    @SuppressWarnings("deprecation")
    @ExtendWith({TableTestPublisher.class, StatesRows.class})
    public static class StatedTableBelowDeprecatedTable {

        @RowOfEachCase({0, 1, 2})
        @io.github.nchaugen.tabletest.junit.TableTest("""
            Value | Doubled?
            10    | 20
            """)
        @TableTest("""
            Value | Doubled?
            1     | 3
            2     | 4
            """)
        void doubles(int value, int doubled) {
            assertEquals(doubled, value * 2);
        }
    }

    /** Two value sets in the first row give four cases, so the failed row is case 5. */
    @ExtendWith(TableTestPublisher.class)
    public static class NoScenarioColumn {

        @TableTest("""
            Value  | Other  | Limit?
            {1, 2} | {3, 4} | 6
            9      | 1      | 6
            2      | 2      | 6
            """)
        void sumsWithinTheLimit(int value, int other, int limit) {
            assertTrue(value + other <= limit);
        }
    }

    /** Forces reverse completion after each preceding result reaches the real publisher. */
    static final class CompletionOrder {
        private final List<CountDownLatch> completed;
        private final ConcurrentLinkedQueue<Integer> recorded = new ConcurrentLinkedQueue<>();

        CompletionOrder(int invocations) {
            completed = IntStream.range(0, invocations)
                    .mapToObj(index -> new CountDownLatch(1))
                    .toList();
        }

        void awaitSuccessor(int invocation) throws InterruptedException {
            if (invocation < completed.size()) {
                await(completed.get(invocation), "The later invocation did not finish");
            }
        }

        void recorded(ExtensionContext context) {
            String displayName = context.getDisplayName();
            int invocation = Integer.parseInt(displayName.substring(1, displayName.indexOf(']')));
            recorded.add(invocation);
            completed.get(invocation - 1).countDown();
        }
    }

    /** Exercises both outcomes of one expanded row before a separate passing row. */
    @Execution(ExecutionMode.CONCURRENT)
    @ExtendWith(ReverseCompletionPublisher.class)
    public static class ExpandedTable {
        static CompletionOrder completion;

        @TableTest("""
            Scenario | Value  | Value?
            Expanded | {1, 2} | 1
            Control  | 3      | 3
            """)
        void expandedValues(int value, int expected) throws InterruptedException {
            completion.awaitSuccessor(value);
            assertEquals(expected, value);
        }
    }

    /** Signals result recording after the production publisher returns. */
    public static class ReverseCompletionPublisher extends TableTestPublisher {
        @Override
        public void testSuccessful(ExtensionContext context) {
            super.testSuccessful(context);
            ExpandedTable.completion.recorded(context);
        }

        @Override
        public void testFailed(ExtensionContext context, Throwable cause) {
            super.testFailed(context, cause);
            ExpandedTable.completion.recorded(context);
        }
    }
}
