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

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.MediaType;
import org.junit.jupiter.api.extension.TestWatcher;
import org.opentest4j.TestAbortedException;
import org.tabletest.parser.Table;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.IntStream;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;

public class TableTestPublisher implements TestWatcher, AfterAllCallback {

    private static final YamlRenderer YAML_RENDERER = new YamlRenderer();
    private static final String FILENAME_PREFIX = "TABLETEST-";
    private static final String YAML_EXTENSION = ".yaml";

    private final TableTestStore store = new TableTestStore();

    @Override
    public void testSuccessful(ExtensionContext context) {
        recordInvocationResult(context, ResultStatus.PASSED, null);
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        recordInvocationResult(context, ResultStatus.FAILED, cause);
    }

    @Override
    public void testAborted(ExtensionContext context, Throwable cause) {
        recordInvocationResult(context, ResultStatus.ofAborted(cause), cause);
    }

    /**
     * JUnit reports a disabled method here, and also one test case that a condition disables.
     */
    @Override
    public void testDisabled(ExtensionContext context, Optional<String> reason) {
        if (context.getParent().flatMap(ExtensionContext::getTestMethod).isPresent()) {
            recordInvocationResult(
                    context,
                    ResultStatus.SKIPPED,
                    reason.map(TestAbortedException::new).orElse(null));
        } else {
            recordDisabledTable(context, reason);
        }
    }

    private void recordDisabledTable(ExtensionContext context, Optional<String> reason) {
        Method method = context.getRequiredTestMethod();
        TableTestAnnotationResolver.resolveInput(method, context.getRequiredTestClass())
                .ifPresent(input -> {
                    store.registerTable(context, input);
                    Table table = store.getTable(context);
                    new DisabledTable(
                                    table,
                                    JunitColumnRoleExtractor.extract(context, table),
                                    JunitColumnRoleExtractor.extractExpanding(context, table))
                            .skippedResults(DisabledTable.statedReason(method, reason))
                            .forEach(result -> store.storeRowResult(context, result));
                });
    }

    private void recordInvocationResult(ExtensionContext context, ResultStatus status, Throwable cause) {
        // Get the parent context (test template context for parameterized tests)
        context.getParent()
                .ifPresent(parentContext -> parentContext
                        .getTestMethod()
                        .flatMap(method ->
                                TableTestAnnotationResolver.resolveInput(method, parentContext.getRequiredTestClass()))
                        .ifPresent(input -> {
                            // Ensure table metadata is stored (only happens once per test method)
                            store.registerTable(parentContext, input);

                            // Store this invocation's result
                            int rowIndex = getInvocationIndex(context);
                            store.storeRowResult(
                                    parentContext, new RowResult(rowIndex, status, cause, context.getDisplayName()));
                        }));
    }

    private static int getInvocationIndex(ExtensionContext context) {
        // Extract invocation index from the unique ID
        // Format: [engine:junit-jupiter]/[class:...]/[test-template:...]/[test-template-invocation:#N]
        String uniqueId = context.getUniqueId();
        int start = uniqueId.lastIndexOf("#");
        if (start >= 0 && start < uniqueId.length() - 2) {
            int end = uniqueId.indexOf("]", start);
            if (end > start) {
                try {
                    return Integer.parseInt(uniqueId.substring(start + 1, end));
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
        }
        return 0;
    }

    @Override
    public void afterAll(ExtensionContext context) {
        List<ExtensionContext> methodContexts = store.getMethodsToPublish(context);
        if (!methodContexts.isEmpty() || store.hasPublishingNestedClass(context)) {
            TestClassIdentity classIdentity = JunitClassIdentityExtractor.extract(context);
            publishTables(context, methodContexts, classIdentity.slug());
            publishTestClass(context, classIdentity);
            enclosingClassOf(context).ifPresent(store::recordPublishingNestedClass);
        }
    }

    /**
     * The context of the class that encloses a nested test class. A nested class's page sits below
     * its enclosing class's page, so the enclosing class publishes its class file too, even when it
     * holds no table of its own.
     */
    private static Optional<ExtensionContext> enclosingClassOf(ExtensionContext classContext) {
        return classContext.getParent().filter(parent -> parent.getTestClass().isPresent());
    }

    private void publishTables(ExtensionContext classContext, List<ExtensionContext> methodContexts, String classSlug) {
        List<TableTestIdentity> identities =
                methodContexts.stream().map(JunitTestIdentityExtractor::extract).toList();
        List<String> uniqueSlugs = assignUniqueSlugs(identities, classSlug);
        List<String> variants = overloadVariants(methodContexts);

        IntStream.range(0, methodContexts.size())
                .forEach(i -> publishTable(
                        classContext, methodContexts.get(i), identities.get(i), uniqueSlugs.get(i), variants.get(i)));
    }

    /**
     * What tells apart the tables of overloaded methods, which share one method name and so one
     * page ID: each overload's parameter types, as {@code (int, int, int)}. A method with no
     * overload needs none, so its entry is null.
     */
    private static List<String> overloadVariants(List<ExtensionContext> methodContexts) {
        Map<String, Long> frequency = methodContexts.stream()
                .collect(groupingBy(context -> context.getRequiredTestMethod().getName(), counting()));
        return methodContexts.stream()
                .map(ExtensionContext::getRequiredTestMethod)
                .map(method -> frequency.get(method.getName()) > 1 ? parameterTypesOf(method) : null)
                .toList();
    }

    private static String parameterTypesOf(Method method) {
        return java.util.Arrays.stream(method.getParameterTypes())
                .map(Class::getSimpleName)
                .collect(java.util.stream.Collectors.joining(", ", "(", ")"));
    }

    /**
     * Assigns each table a file slug that is unique within the class. The class slug is reserved
     * up front: both files are published into the same directory, so a table slug equal to the
     * class slug would make the two YAML files collide.
     */
    private static List<String> assignUniqueSlugs(List<TableTestIdentity> identities, String reservedClassSlug) {
        Map<String, Long> frequency = identities.stream().collect(groupingBy(TableTestIdentity::slug, counting()));
        frequency.merge(reservedClassSlug, 1L, Long::sum);
        Map<String, Integer> counters = new HashMap<>();
        return identities.stream()
                .map(identity -> {
                    String slug = identity.slug();
                    if (frequency.get(slug) <= 1) {
                        return slug;
                    }
                    int counter = counters.merge(slug, 1, Integer::sum);
                    return slug + "-" + counter;
                })
                .toList();
    }

    private void publishTable(
            ExtensionContext classContext,
            ExtensionContext methodContext,
            TableTestIdentity identity,
            String uniqueSlug,
            String variant) {
        Table table = store.getTable(methodContext);
        List<RowResult> rowResults = store.getRowResults(methodContext);
        if (table == null || rowResults == null) {
            return;
        }

        TableTestData data = createTableTestData(methodContext, identity, uniqueSlug, table, rowResults);

        publishFile(classContext, uniqueSlug, (Path path) -> {
            store.storePublishedTableTest(
                    methodContext,
                    new PublishedTableTestInfo(
                            path, identity.title(), methodContext.getRequiredTestMethod(), uniqueSlug, variant));
            return YAML_RENDERER.render(data);
        });
    }

    private static TableTestData createTableTestData(
            ExtensionContext methodContext,
            TableTestIdentity identity,
            String uniqueSlug,
            Table table,
            List<RowResult> rowResults) {
        ExpandingColumns expandingColumns = JunitColumnRoleExtractor.extractExpanding(methodContext, table);
        ColumnRoles columnRoles = JunitColumnRoleExtractor.extract(methodContext, table);
        DeclaredColumnRoles declaredColumnRoles = JunitColumnRoleExtractor.extractDeclared(methodContext, table);
        return TableTestDataFactory.create(
                table,
                new TableTestIdentity(identity.methodName(), uniqueSlug, identity.title(), identity.description()),
                columnRoles,
                declaredColumnRoles,
                expandingColumns,
                rowRolesOf(methodContext, table, rowResults, expandingColumns),
                withComparedCells(
                        methodContext,
                        rowResults,
                        new ComparedCells(table, columnRoles, declaredColumnRoles, expandingColumns)));
    }

    /**
     * The position of a case names its row only when the cases of the table come first. Below another
     * source no failure can tell which cell it is about.
     */
    private static List<RowResult> withComparedCells(
            ExtensionContext methodContext, List<RowResult> rowResults, ComparedCells cells) {
        return CaseSources.hasSourceAboveTable(methodContext.getRequiredTestMethod())
                ? rowResults
                : cells.foundFor(rowResults);
    }

    /**
     * The position of a case names its row only when the cases of the table come first. Below another
     * source the number of cases before the table is not known, so the rows get no result.
     */
    private static RowRoles rowRolesOf(
            ExtensionContext methodContext,
            Table table,
            List<RowResult> rowResults,
            ExpandingColumns expandingColumns) {
        return CaseSources.hasSourceAboveTable(methodContext.getRequiredTestMethod())
                ? RowRoles.NO_ROLES
                : new RowRoles(table, rowResults, expandingColumns);
    }

    public void publishTestClass(ExtensionContext context) {
        publishTestClass(context, JunitClassIdentityExtractor.extract(context));
    }

    private void publishTestClass(ExtensionContext context, TestClassIdentity identity) {
        List<PublishedTableTestInfo> publishedTests = store.getPublishedTableTests(context);
        SourceOrder sourceOrder = SourceOrder.of(
                context.getRequiredTestClass(),
                publishedTests.stream().map(PublishedTableTestInfo::method).toList());

        publishFile(context, identity.slug(), (Path path) -> {
            List<PublishedTableTest> tableTests =
                    buildPublishedTableTests(path.getParent(), publishedTests, sourceOrder);
            TestClassData data = new TestClassData(
                    identity.className(), identity.slug(), identity.title(), identity.description(), tableTests);
            return YAML_RENDERER.render(data);
        });
    }

    @SuppressWarnings("removal")
    private static void publishFile(ExtensionContext context, String fileName, Function<Path, String> renderer) {
        context.publishFile(
                FILENAME_PREFIX + fileName + YAML_EXTENSION,
                MediaType.TEXT_PLAIN_UTF_8,
                path -> Files.writeString(path, renderer.apply(path)));
    }

    private static List<PublishedTableTest> buildPublishedTableTests(
            Path classDir, List<PublishedTableTestInfo> tests, SourceOrder sourceOrder) {
        if (tests == null || tests.isEmpty()) {
            return List.of();
        }
        return tests.stream()
                .map(info -> new PublishedTableTest(
                        relativizePath(classDir, info.path()),
                        info.title(),
                        info.method().getName(),
                        info.slug(),
                        info.variant(),
                        sourceOrder.positionOf(info.method())))
                .toList();
    }

    private static String relativizePath(Path baseDir, Path target) {
        if (baseDir == null || target == null) {
            return target != null ? target.toString() : null;
        }
        try {
            return baseDir.relativize(target).toString();
        } catch (IllegalArgumentException e) {
            return target.toString();
        }
    }
}
