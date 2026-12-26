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

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.engine.OutputDirectoryCreator;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.tabletest.junit.Description;
import org.tabletest.junit.Scenario;
import org.tabletest.junit.TableTest;

import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

class TableTestPublisherTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldPublishYamlForPassingTableTest() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(AllRowsPassTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(3).failed(0));

        Path yamlFile = findExpectedYamlFile(tempDir, "All rows pass");
        assertTrue(Files.exists(yamlFile), "YAML file should exist");

        assertEquals("""
                "formatVersion": !!int "1"
                "methodName": "allRowsPass"
                "slug": "all-rows-pass"
                "title": "All rows pass"
                "description": "Verifying published result when all rows pass."
                "headers":
                - "value": "a"
                - "value": "b"
                - "value": "sum?"
                  "roles":
                  - "expectation"
                  - "scenario"
                "rows":
                - - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "2"
                    "roles":
                    - "expectation"
                    - "scenario"
                    - "passed"
                - - "value": "2"
                    "roles":
                    - "passed"
                  - "value": "2"
                    "roles":
                    - "passed"
                  - "value": "4"
                    "roles":
                    - "expectation"
                    - "scenario"
                    - "passed"
                - - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "6"
                    "roles":
                    - "expectation"
                    - "scenario"
                    - "passed"
                "rowResults":
                - "rowIndex": !!int "1"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[1] 2"
                - "rowIndex": !!int "2"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[2] 4"
                - "rowIndex": !!int "3"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[3] 6"
                """, Files.readString(yamlFile));
    }

    @Test
    void shouldPublishYamlForFailingTableTest() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(OneRowFailsTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(2).failed(1));

        Path yamlFile = findExpectedYamlFile(tempDir, "One row fails");
        assertTrue(Files.exists(yamlFile), "YAML file should exist");

        assertEquals("""
                "formatVersion": !!int "1"
                "methodName": "oneRowFails"
                "slug": "one-row-fails"
                "title": "One row fails"
                "description": "Verifying published result when there is a row failure."
                "headers":
                - "value": "Scenario"
                  "roles":
                  - "scenario"
                - "value": "a"
                - "value": "b"
                - "value": "sum?"
                  "roles":
                  - "expectation"
                "rows":
                - - "value": "Should pass"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "2"
                    "roles":
                    - "expectation"
                    - "passed"
                - - "value": "Should fail"
                    "roles":
                    - "scenario"
                    - "failed"
                  - "value": "2"
                    "roles":
                    - "failed"
                  - "value": "2"
                    "roles":
                    - "failed"
                  - "value": "5"
                    "roles":
                    - "expectation"
                    - "failed"
                - - "value": "Should also pass"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "6"
                    "roles":
                    - "expectation"
                    - "passed"
                "rowResults":
                - "rowIndex": !!int "1"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[1] Should pass"
                - "rowIndex": !!int "2"
                  "passed": !!bool "false"
                  "status": "failed"
                  "displayName": "[2] Should fail"
                  "errorMessage": "expected: <5> but was: <4>"
                  "expected": "5"
                  "actual": "4"
                  "expectedColumn": !!int "4"
                  "actualValue": "4"
                - "rowIndex": !!int "3"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[3] Should also pass"
                """, Files.readString(yamlFile));
    }

    private @NonNull OutputDirectoryCreator createOutputDirectoryCreator() {
        return new OutputDirectoryCreator() {
            @Override
            public Path getRootDirectory() {
                return tempDir;
            }

            @Override
            public Path createOutputDirectory(TestDescriptor testDescriptor) {
                return tempDir;
            }
        };
    }

    @Test
    void shouldPublishTestClassYaml() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(AllRowsPassTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(3).succeeded(3).failed(0));

        Path classYamlFile = findExpectedYamlFile(tempDir, "Verifying YAML Output");
        assertTrue(Files.exists(classYamlFile), "Class YAML file should exist");

        assertEquals("""
                "formatVersion": !!int "1"
                "className": "org.tabletest.reporter.junit.TableTestPublisherTest$AllRowsPassTest"
                "slug": "verifying-yaml-output"
                "title": "Verifying YAML Output"
                "description": "This test class verified that the published YAML files contain the expected output."
                "tableTests":
                - "path": "TABLETEST-all-rows-pass.yaml"
                  "title": "All rows pass"
                  "methodName": "allRowsPass"
                  "slug": "all-rows-pass"
                  "position": !!int "1"
                """, Files.readString(classYamlFile));
    }

    @Test
    void shouldPublishYamlForSetExpansionWithScenario() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(SetExpansionTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(8).succeeded(6).failed(2));

        Path yamlFile = findExpectedYamlFile(tempDir, "One expanded row with scenario name fails");
        assertTrue(Files.exists(yamlFile), "YAML file should exist");

        assertEquals("""
                "formatVersion": !!int "1"
                "methodName": "oneRowWithScenarioFails"
                "slug": "one-expanded-row-with-scenario-name-fails"
                "title": "One expanded row with scenario name fails"
                "headers":
                - "value": "Scenario"
                  "roles":
                  - "scenario"
                - "value": "a"
                - "value": "b"
                - "value": "sum?"
                  "roles":
                  - "expectation"
                "rows":
                - - "value": "Should pass"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "2"
                    "roles":
                    - "expectation"
                    - "passed"
                - - "value": "Should fail for one"
                    "roles":
                    - "scenario"
                    - "failed"
                  - "value": "2"
                    "roles":
                    - "failed"
                  - "value": !!set
                      "2": !!null "null"
                      "3": !!null "null"
                    "roles":
                    - "failed"
                    - "value-set"
                  - "value": "5"
                    "roles":
                    - "expectation"
                    - "failed"
                - - "value": "Should also pass"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "6"
                    "roles":
                    - "expectation"
                    - "passed"
                "rowResults":
                - "rowIndex": !!int "1"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[1] Should pass"
                - "rowIndex": !!int "2"
                  "passed": !!bool "false"
                  "status": "failed"
                  "displayName": "[2] Should fail for one (b = 2)"
                  "errorMessage": "expected: <5> but was: <4>"
                  "expected": "5"
                  "actual": "4"
                  "expectedColumn": !!int "4"
                  "actualValue": "4"
                - "rowIndex": !!int "3"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[3] Should fail for one (b = 3)"
                - "rowIndex": !!int "4"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[4] Should also pass"
                """, Files.readString(yamlFile));
    }

    @Test
    void shouldPublishYamlForSetExpansionWithoutScenario() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(SetExpansionTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(8).succeeded(6).failed(2));

        Path yamlFile = findExpectedYamlFile(tempDir, "One expanded row without scenario name fails");
        assertTrue(Files.exists(yamlFile), "YAML file should exist");

        // The position of a case in the run names its row, so a table needs no scenario column for the roles.
        assertEquals("""
                "formatVersion": !!int "1"
                "methodName": "oneRowWithoutScenarioFails"
                "slug": "one-expanded-row-without-scenario-name-fails"
                "title": "One expanded row without scenario name fails"
                "headers":
                - "value": "a"
                - "value": "b"
                - "value": "sum?"
                  "roles":
                  - "expectation"
                "rows":
                - - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "1"
                    "roles":
                    - "passed"
                  - "value": "2"
                    "roles":
                    - "expectation"
                    - "passed"
                - - "value": "2"
                    "roles":
                    - "failed"
                  - "value": !!set
                      "2": !!null "null"
                      "3": !!null "null"
                    "roles":
                    - "failed"
                    - "value-set"
                  - "value": "5"
                    "roles":
                    - "expectation"
                    - "failed"
                - - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "3"
                    "roles":
                    - "passed"
                  - "value": "6"
                    "roles":
                    - "expectation"
                    - "passed"
                "rowResults":
                - "rowIndex": !!int "1"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[1] 1, 1, 2"
                - "rowIndex": !!int "2"
                  "passed": !!bool "false"
                  "status": "failed"
                  "displayName": "[2] 2, 2, 5"
                  "errorMessage": "expected: <5> but was: <4>"
                  "expected": "5"
                  "actual": "4"
                  "expectedColumn": !!int "3"
                  "actualValue": "4"
                - "rowIndex": !!int "3"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[3] 2, 3, 5"
                - "rowIndex": !!int "4"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[4] 3, 3, 6"
                """, Files.readString(yamlFile));
    }

    @Test
    void shouldNotPublishTestClassYamlWhenNoTableTestMethods() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(NoTableTestMethodsTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(1).succeeded(1).failed(0));

        // Verify no YAML files were generated for this class
        try (var paths = Files.walk(tempDir)) {
            long yamlFileCount = paths.filter(p -> p.getFileName().toString().startsWith("TABLETEST-"))
                    .filter(p -> p.getFileName().toString().endsWith(".yaml"))
                    .count();
            assertEquals(0, yamlFileCount, "No YAML files should be generated for class without @TableTest methods");
        }
    }

    @Test
    void shouldPublishRolesDeclaredByParameterAnnotations() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(DeclaredColumnRolesTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(2).succeeded(2).failed(0));

        Path yamlFile = findExpectedYamlFile(tempDir, "Declared column roles");
        assertEquals("""
                "formatVersion": !!int "1"
                "methodName": "declaredColumnRoles"
                "slug": "declared-column-roles"
                "title": "Declared column roles"
                "description": "Verifying published roles declared by the parameter annotations."
                "headers":
                - "value": "Scenario"
                  "roles":
                  - "scenario"
                - "value": "Ingredient"
                  "roles":
                  - "ingredient"
                - "value": "Note"
                  "roles":
                  - "expectation"
                - "value": "Portions?"
                  "roles":
                  - "expectation"
                "rows":
                - - "value": "One apple"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value": "apple"
                    "roles":
                    - "passed"
                    - "ingredient"
                  - "value": "in a basket"
                    "roles":
                    - "passed"
                    - "expectation"
                  - "value": "1"
                    "roles":
                    - "expectation"
                    - "passed"
                - - "value": "Two apples"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value": "apple"
                    "roles":
                    - "passed"
                    - "ingredient"
                  - "value": "on a plate"
                    "roles":
                    - "passed"
                    - "expectation"
                  - "value": "2"
                    "roles":
                    - "expectation"
                    - "passed"
                "rowResults":
                - "rowIndex": !!int "1"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[1] One apple"
                - "rowIndex": !!int "2"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[2] Two apples"
                """, Files.readString(yamlFile));
    }

    @Test
    void shouldPublishLinesRoleAndJoinCellLinesIntoText() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(LinesColumnTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(2).succeeded(2).failed(0));

        Path yamlFile = findExpectedYamlFile(tempDir, "Lines column");
        assertEquals("""
                "formatVersion": !!int "1"
                "methodName": "linesColumn"
                "slug": "lines-column"
                "title": "Lines column"
                "description": "Verifying what a @Lines column publishes and what its parameter receives."
                "headers":
                - "value": "Scenario"
                  "roles":
                  - "scenario"
                - "value": "Source"
                  "roles":
                  - "lines"
                - "value": "Line Count?"
                  "roles":
                  - "expectation"
                "rows":
                - - "value": "One line"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value":
                    - "alpha"
                    "roles":
                    - "passed"
                    - "lines"
                  - "value": "1"
                    "roles":
                    - "expectation"
                    - "passed"
                - - "value": "Two lines"
                    "roles":
                    - "scenario"
                    - "passed"
                  - "value":
                    - "alpha"
                    - "beta"
                    "roles":
                    - "passed"
                    - "lines"
                  - "value": "2"
                    "roles":
                    - "expectation"
                    - "passed"
                "rowResults":
                - "rowIndex": !!int "1"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[1] One line"
                - "rowIndex": !!int "2"
                  "passed": !!bool "true"
                  "status": "passed"
                  "displayName": "[2] Two lines"
                """, Files.readString(yamlFile));
    }

    private Path findExpectedYamlFile(Path baseDir, String name) throws IOException {
        String expectedFilename = "TABLETEST-" + Slugger.slugify(name) + ".yaml";
        try (var paths = Files.walk(baseDir)) {
            return paths.filter(p -> p.getFileName().toString().equals(expectedFilename))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Expected YAML file not found: " + expectedFilename));
        }
    }

    // Test classes that will be executed by EngineTestKit
    // These must be public for EngineTestKit to discover them

    @DisplayName("Verifying YAML Output")
    @Description("This test class verified that the published YAML files contain the expected output.")
    @ExtendWith(TableTestPublisher.class)
    public static class AllRowsPassTest {
        @DisplayName("All rows pass")
        @Description("Verifying published result when all rows pass.")
        @TableTest("""
            a | b | sum?
            1 | 1 | 2
            2 | 2 | 4
            3 | 3 | 6
            """)
        public void allRowsPass(int a, int b, @Scenario int sum) {
            assertEquals(sum, a + b);
        }
    }

    @ExtendWith(TableTestPublisher.class)
    public static class OneRowFailsTest {
        @DisplayName("One row fails")
        @Description("Verifying published result when there is a row failure.")
        @TableTest("""
            Scenario         | a | b | sum?
            Should pass      | 1 | 1 | 2
            Should fail      | 2 | 2 | 5
            Should also pass | 3 | 3 | 6
            """)
        public void oneRowFails(int a, int b, int sum) {
            assertEquals(sum, a + b);
        }
    }

    @ExtendWith(TableTestPublisher.class)
    public static class SetExpansionTest {
        @DisplayName("One expanded row with scenario name fails")
        @TableTest("""
            Scenario            | a | b      | sum?
            Should pass         | 1 | 1      | 2
            Should fail for one | 2 | {2, 3} | 5
            Should also pass    | 3 | 3      | 6
            """)
        public void oneRowWithScenarioFails(int a, int b, int sum) {
            assertEquals(sum, a + b);
        }

        @DisplayName("One expanded row without scenario name fails")
        @TableTest("""
            a | b      | sum?
            1 | 1      | 2
            2 | {2, 3} | 5
            3 | 3      | 6
            """)
        public void oneRowWithoutScenarioFails(int a, int b, int sum) {
            assertEquals(sum, a + b);
        }
    }

    @Test
    void shouldPublishDistinctYamlFilesForOverloadedMethods() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(OverloadedMethodsTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(4).succeeded(4).failed(0));

        Path yaml1 = findExpectedYamlFile(tempDir, "overloaded-methods-1");
        Path yaml2 = findExpectedYamlFile(tempDir, "overloaded-methods-2");
        assertTrue(Files.exists(yaml1), "First overloaded method YAML should exist");
        assertTrue(Files.exists(yaml2), "Second overloaded method YAML should exist");

        String content1 = Files.readString(yaml1);
        String content2 = Files.readString(yaml2);
        assertTrue(content1.contains("\"slug\": \"overloaded-methods-1\""), "First YAML should have slug -1");
        assertTrue(content2.contains("\"slug\": \"overloaded-methods-2\""), "Second YAML should have slug -2");
    }

    @Test
    void shouldStateThePositionOfEachTableInTheSource() throws IOException {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(TablesInAnOrderTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        String classYaml = Files.readString(findExpectedYamlFile(tempDir, "tables-in-an-order-test"));
        assertTrue(classYaml.contains("""
                  "slug": "totals"
                  "position": !!int "1"
                """), classYaml);
        assertTrue(classYaml.contains("""
                  "slug": "items"
                  "position": !!int "2"
                """), classYaml);
        assertTrue(classYaml.contains("""
                  "slug": "discounts"
                  "position": !!int "3"
                """), classYaml);
    }

    @ExtendWith(TableTestPublisher.class)
    public static class TablesInAnOrderTest {
        @TableTest("""
            a
            1
            """)
        public void totals(int a) {}

        @TableTest("""
            a
            1
            """)
        public void items(int a) {}

        @TableTest("""
            a
            1
            """)
        public void discounts(int a) {}
    }

    @Test
    void shouldTellOverloadsApartByTheirParameterTypes() throws IOException {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(OverloadedMethodsTest.class), selectClass(UnnamedTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        String overloadedClassYaml = Files.readString(findExpectedYamlFile(tempDir, "overloaded-methods-test"));
        assertTrue(overloadedClassYaml.contains("\"variant\": \"(int, int, int)\""), overloadedClassYaml);
        assertTrue(overloadedClassYaml.contains("\"variant\": \"(double, double, double)\""), overloadedClassYaml);

        String plainClassYaml = Files.readString(findExpectedYamlFile(tempDir, "unnamed-test"));
        assertFalse(plainClassYaml.contains("variant"), "A method with no overload needs no variant");
    }

    @ExtendWith(TableTestPublisher.class)
    public static class OverloadedMethodsTest {
        @DisplayName("Overloaded methods")
        @TableTest("""
            a | b | sum?
            1 | 1 | 2
            2 | 2 | 4
            """)
        public void overloadedMethods(int a, int b, @Scenario int sum) {
            assertEquals(sum, a + b);
        }

        @DisplayName("Overloaded methods")
        @TableTest("""
            a   | b   | sum?
            1.0 | 1.0 | 2.0
            2.0 | 2.0 | 4.0
            """)
        public void overloadedMethods(double a, double b, @Scenario double sum) {
            assertEquals(sum, a + b, 0.001);
        }
    }

    @Test
    void shouldTitleAndSlugAPageAfterTheTestWhenNeitherIsNamed() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(UnnamedTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(1).succeeded(1).failed(0));

        String tableYaml = Files.readString(findExpectedYamlFile(tempDir, "parse-html-document"));
        assertTrue(tableYaml.contains("\"title\": \"Parse HTML Document\""), "Method name should become the title");
        assertTrue(tableYaml.contains("\"slug\": \"parse-html-document\""), "Method name should become the slug");

        String classYaml = Files.readString(findExpectedYamlFile(tempDir, "unnamed-test"));
        assertTrue(classYaml.contains("\"title\": \"Unnamed Test\""), "Class name should become the title");
    }

    /** Neither the class nor the method is named, so both titles are derived from the code. */
    @ExtendWith(TableTestPublisher.class)
    public static class UnnamedTest {
        @TableTest("""
            a | b | sum?
            1 | 1 | 2
            """)
        public void parseHTMLDocument(int a, int b, @Scenario int sum) {
            assertEquals(sum, a + b);
        }
    }

    @ExtendWith(TableTestPublisher.class)
    public static class NoTableTestMethodsTest {
        @Test
        public void regularTestMethod() {
            assertEquals(2, 1 + 1);
        }
    }

    @Test
    void shouldPublishEachEnclosingClassOfAPublishingNestedClass() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(OrderPlacementTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(1).succeeded(1).failed(0));

        assertEquals("""
                "formatVersion": !!int "1"
                "className": "org.tabletest.reporter.junit.TableTestPublisherTest$OrderPlacementTest"
                "slug": "placing-an-order"
                "title": "Placing an order"
                "description": "Applies to a basket of any size."
                "tableTests": []
                """, Files.readString(findExpectedYamlFile(tempDir, "placing-an-order")));
        assertEquals("""
                "formatVersion": !!int "1"
                "className": "org.tabletest.reporter.junit.TableTestPublisherTest$OrderPlacementTest$WithADiscount"
                "slug": "with-a-discount"
                "title": "With A Discount"
                "tableTests": []
                """, Files.readString(findExpectedYamlFile(tempDir, "with-a-discount")));
    }

    @DisplayName("Placing an order")
    @Description("Applies to a basket of any size.")
    @ExtendWith(TableTestPublisher.class)
    public static class OrderPlacementTest {
        @Nested
        class WithADiscount {
            @Nested
            class WhenEmpty {
                @TableTest("""
                    a | b | sum?
                    1 | 2 | 3
                    """)
                public void items(int a, int b, int sum) {
                    assertEquals(sum, a + b);
                }
            }
        }
    }

    @Test
    void shouldKeepClassAndTableFilesDistinctWhenSlugsCollide() throws IOException {
        var results = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(SlugCollisionTest.class))
                .enableImplicitConfigurationParameters(true)
                .outputDirectoryCreator(createOutputDirectoryCreator())
                .execute();

        results.testEvents()
                .assertStatistics(stats -> stats.started(1).succeeded(1).failed(0));

        Path classYaml = findExpectedYamlFile(tempDir, "Colliding Name");
        Path tableYaml = findExpectedYamlFile(tempDir, "colliding-name-1");

        String classContent = Files.readString(classYaml);
        assertTrue(classContent.contains("\"className\""), "Class YAML should be the class index file");
        assertTrue(
                classContent.contains("\"path\": \"TABLETEST-colliding-name-1.yaml\""),
                "Class YAML should reference the suffixed table file");
        assertTrue(
                Files.readString(tableYaml).contains("\"slug\": \"colliding-name-1\""),
                "Table YAML should carry the suffixed slug");
    }

    @DisplayName("Colliding Name")
    @ExtendWith(TableTestPublisher.class)
    public static class SlugCollisionTest {
        @DisplayName("Colliding Name")
        @TableTest("""
            a | b | sum?
            1 | 1 | 2
            """)
        public void collidingName(int a, int b, @Scenario int sum) {
            assertEquals(sum, a + b);
        }
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    @ColumnRole
    public @interface Ingredient {}

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    @ColumnRole("expectation")
    public @interface Verdict {}

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    @ColumnRole("Not A Token")
    public @interface Unpublishable {}

    @ExtendWith(TableTestPublisher.class)
    public static class DeclaredColumnRolesTest {
        @DisplayName("Declared column roles")
        @Description("Verifying published roles declared by the parameter annotations.")
        @TableTest("""
            Scenario   | Ingredient | Note        | Portions?
            One apple  | apple      | in a basket | 1
            Two apples | apple      | on a plate  | 2
            """)
        public void declaredColumnRoles(
                @Ingredient String ingredient, @Verdict String note, @Unpublishable int portions) {
            assertTrue(portions > 0, ingredient + " " + note);
        }
    }

    @ExtendWith(TableTestPublisher.class)
    public static class LinesColumnTest {
        @DisplayName("Lines column")
        @Description("Verifying what a @Lines column publishes and what its parameter receives.")
        @TableTest("""
            Scenario  | Source        | Line Count?
            One line  | [alpha]       | 1
            Two lines | [alpha, beta] | 2
            """)
        public void linesColumn(@Lines String source, int lineCount) {
            assertEquals(lineCount, source.split("\n", -1).length);
        }
    }
}
