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

import org.junit.jupiter.api.extension.ExtensionContext;
import org.tabletest.junit.Scenario;
import org.tabletest.parser.Table;

import java.lang.annotation.Annotation;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Derives column roles from JUnit context and the parsed table.
 */
final class JunitColumnRoleExtractor {

    static final Pattern DEFAULT_EXPECTATION_PATTERN = Pattern.compile(".*\\?$");

    static ColumnRoles extract(ExtensionContext context, Table table) {
        return rolesOf(
                table,
                getExplicitScenarioColumn(context),
                context.getRequiredTestMethod().getParameterCount(),
                expectationPattern(context));
    }

    /**
     * Derives the scenario column and the expectation columns of a table. A table with more columns
     * than parameters has its scenario in the first column, unless a parameter takes the scenario.
     */
    static ColumnRoles rolesOf(
            Table table, OptionalInt scenarioParameter, int parameterCount, Pattern expectationPattern) {
        OptionalInt scenarioIndex =
                scenarioParameter.isPresent() ? scenarioParameter : implicitScenarioColumn(table, parameterCount);
        return new ColumnRoles(scenarioIndex, expectationIndices(table, expectationPattern));
    }

    /**
     * Collects the columns whose set value expands the row. A column expands when the parameter
     * bound to it cannot hold a whole set, as a {@code Set}, a {@code Collection} and an
     * {@code Object} can.
     */
    static ExpandingColumns extractExpanding(ExtensionContext context, Table table) {
        return expandingOf(
                table,
                Arrays.stream(context.getRequiredTestMethod().getParameters())
                        .map(parameter -> parameter.getType().isAssignableFrom(Set.class))
                        .toList());
    }

    /**
     * @param parameterTakesSet for each parameter in order, whether it takes a whole set
     * @return the columns whose set value expands the row. Parameters are matched to columns from
     * the right, since a table with more columns than parameters leaves its first column unbound
     */
    static ExpandingColumns expandingOf(Table table, List<Boolean> parameterTakesSet) {
        int unboundColumns = Math.max(0, table.columnCount() - parameterTakesSet.size());
        return new ExpandingColumns(IntStream.range(0, parameterTakesSet.size())
                .filter(index -> !parameterTakesSet.get(index))
                .map(index -> index + unboundColumns)
                .boxed()
                .collect(Collectors.toSet()));
    }

    /**
     * Collects the roles each column declares through the annotations on the parameter it binds to.
     * A table with more columns than parameters leaves its first column unbound, so parameters are
     * matched to columns from the right.
     */
    static DeclaredColumnRoles extractDeclared(ExtensionContext context, Table table) {
        Parameter[] parameters = context.getRequiredTestMethod().getParameters();
        int unboundColumns = Math.max(0, table.columnCount() - parameters.length);

        return new DeclaredColumnRoles(IntStream.range(0, parameters.length)
                .mapToObj(index -> Map.entry(index + unboundColumns, publishableRolesOf(parameters[index])))
                .filter(entry -> !entry.getValue().isEmpty())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    /**
     * Reports the roles a parameter declares that can be published, warning about the rest. A token
     * shadowing a role the reporter derives is published anyway — the column is styled as that role
     * without being treated as one.
     */
    private static List<String> publishableRolesOf(Parameter parameter) {
        List<String> declared = declaredRolesOf(parameter);
        declared.stream().filter(ColumnRoleTokens::isMalformed).forEach(token -> warnMalformed(parameter, token));
        declared.stream().filter(ColumnRoleTokens::isComputedRole).forEach(token -> warnShadowed(parameter, token));
        return declared.stream()
                .filter(token -> !ColumnRoleTokens.isMalformed(token))
                .toList();
    }

    private static List<String> declaredRolesOf(Parameter parameter) {
        return Arrays.stream(parameter.getAnnotations())
                .flatMap(annotation -> declaredRolesOf(annotation.annotationType(), new HashSet<>()))
                .distinct()
                .toList();
    }

    /**
     * Searches an annotation and its meta-annotations for a {@link ColumnRole} declaration. Each
     * annotation type is visited at most once, so cyclic meta-annotations cannot recurse forever.
     */
    private static Stream<String> declaredRolesOf(
            Class<? extends Annotation> annotationType, Set<Class<? extends Annotation>> visited) {
        if (isLanguageMetaAnnotation(annotationType) || !visited.add(annotationType)) {
            return Stream.empty();
        }
        return NamedAnnotation.on(annotationType, ColumnRole.class.getName())
                .map(declaration ->
                        Stream.of(ColumnRoleTokens.tokenFor(declaration.text("value"), annotationType.getSimpleName())))
                .orElseGet(() -> Arrays.stream(annotationType.getAnnotations())
                        .flatMap(meta -> declaredRolesOf(meta.annotationType(), visited)));
    }

    /**
     * Language-provided meta-annotations (Retention, Target, etc.) cannot declare a role and are
     * skipped. Matches on the type name rather than {@code Class.getPackage()}, which can return null.
     */
    private static boolean isLanguageMetaAnnotation(Class<? extends Annotation> annotationType) {
        String typeName = annotationType.getName();
        return typeName.startsWith("java.lang.annotation.") || typeName.startsWith("kotlin.annotation.");
    }

    private static void warnMalformed(Parameter parameter, String token) {
        System.err.printf(
                "tabletest-reporter: column role \"%s\" declared on parameter \"%s\" is not published - "
                        + "a role must be lower-case words joined by single hyphens%n",
                token, parameter.getName());
    }

    private static void warnShadowed(Parameter parameter, String token) {
        System.err.printf(
                "tabletest-reporter: column role \"%s\" declared on parameter \"%s\" is a role the reporter "
                        + "derives itself - the column is styled as one but is not treated as one%n",
                token, parameter.getName());
    }

    private static final String DEPRECATED_SCENARIO_CLASS = "io.github.nchaugen.tabletest.junit.Scenario";

    private static OptionalInt getExplicitScenarioColumn(ExtensionContext context) {
        return IntStream.range(0, context.getRequiredTestMethod().getParameterCount())
                .filter(i -> isScenarioAnnotated(context.getRequiredTestMethod().getParameters()[i]))
                .findFirst();
    }

    private static boolean isScenarioAnnotated(Parameter parameter) {
        return NamedAnnotation.on(parameter, Scenario.class.getName(), DEPRECATED_SCENARIO_CLASS)
                .isPresent();
    }

    private static OptionalInt implicitScenarioColumn(Table table, int parameterCount) {
        return table.headers().size() > parameterCount ? OptionalInt.of(0) : OptionalInt.empty();
    }

    private static Pattern expectationPattern(ExtensionContext context) {
        return context.getConfigurationParameter("tabletest.reporter.expectation.pattern")
                .map(Pattern::compile)
                .orElse(DEFAULT_EXPECTATION_PATTERN);
    }

    private static Set<Integer> expectationIndices(Table table, Pattern pattern) {
        return IntStream.range(0, table.headers().size())
                .filter(i -> pattern.matcher(table.header(i)).matches())
                .boxed()
                .collect(Collectors.toSet());
    }
}
