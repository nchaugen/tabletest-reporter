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
package org.tabletest.maven;

import org.apache.maven.plugin.MojoFailureException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportMojoTest {

    @TempDir
    Path tempDir;

    @Test
    void execute_generates_output_from_minimal_yaml_asciidoc_default() throws Exception {
        // Arrange: create input/output directories and minimal YAML structure
        Path inDir = tempDir.resolve("in");
        Path testClassDir = inDir.resolve("org.example.CalendarTest");
        Path tableDir = testClassDir.resolve("leapYearRules(java.time.Year, boolean)");
        Files.createDirectories(tableDir);

        Files.writeString(testClassDir.resolve("TABLETEST-calendar-calculations.yaml"), """
            "className": "org.example.CalendarTest"
            "slug": "calendar-calculations"
            "title": "Calendar"
            "description": "Various rules for calendar calculations."
            "tableTests":
              - "path": "leapYearRules(java.time.Year, boolean)/TABLETEST-leap-year-rules.yaml"
                "methodName": "leapYearRules"
                "slug": "leap-year-rules"
            """);

        Files.writeString(tableDir.resolve("TABLETEST-leap-year-rules.yaml"), """
            "title": "Leap Year Rules with Single Example"
            "description": "The leap year rules should be well-known."
            "headers":
              - "value": "Scenario"
              - "value": "Year"
              - "value": "Is Leap Year?"
            "rows":
                - - "value": "Not divisible by 4"
                  - "value": "2001"
                  - "value": "No"
                - - "value": "Divisible by 4"
                  - "value": "2004"
                  - "value": "Yes"
            """);

        Path outDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "asciidoc");
        setField(mojo, "inputDirectory", inDir.toFile());
        setField(mojo, "outputDirectory", outDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        // Act
        mojo.execute();

        // Assert
        assertThat(outDir.resolve("calendar-calculations").resolve("index.adoc"))
                .exists();
        assertThat(outDir.resolve("calendar-calculations").resolve("leap-year-rules.adoc"))
                .exists();
    }

    @Test
    void execute_fails_when_input_directory_missing() {
        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "markdown");
        setField(mojo, "inputDirectory", new File(tempDir.resolve("missing").toString()));
        setField(mojo, "outputDirectory", tempDir.resolve("out").toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Input directory");
    }

    @Test
    void execute_uses_custom_template_when_template_directory_provided() throws Exception {
        Path inputDir = setupInputDirectory(tempDir);
        Path templateDir = setupCustomTemplateDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "asciidoc");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "templateDirectory", templateDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        mojo.execute();

        Path generatedFile = findGeneratedFile(outputDir, ".adoc");
        String content = Files.readString(generatedFile);

        assertThat(content).contains("CUSTOM HEADER");
        assertThat(content).contains("Custom template content");
        assertThat(content).contains("CUSTOM FOOTER");
        assertThat(content).doesNotContain("[%header%autowidth,cols=");
    }

    @Test
    void execute_fails_when_template_directory_does_not_exist() throws IOException {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");
        Path nonexistentDir = tempDir.resolve("nonexistent");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "asciidoc");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "templateDirectory", nonexistentDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Template directory does not exist");
    }

    @Test
    void execute_fails_when_template_directory_is_not_a_directory() throws IOException {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");
        Path notADirectory = tempDir.resolve("file.txt");
        Files.writeString(notADirectory, "not a directory");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "asciidoc");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "templateDirectory", notADirectory.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Template path is not a directory");
    }

    @Test
    void execute_adds_the_site_parameters_to_every_html_page() throws Exception {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "html");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());
        setField(mojo, "siteStylesheets", List.of("/site/site.css"));
        setField(mojo, "siteScripts", List.of("/site/site.js"));
        setField(mojo, "themeToggle", Boolean.FALSE);
        setField(
                mojo,
                "siteHeader",
                Files.writeString(tempDir.resolve("header.html"), "<nav>Site</nav>")
                        .toFile());

        mojo.execute();

        String content = Files.readString(outputDir.resolve("index.html"));
        assertThat(content).contains("<nav>Site</nav>");
        assertThat(content).contains("<link rel=\"stylesheet\" href=\"/site/site.css\">");
        assertThat(content).contains("<script src=\"/site/site.js\" defer></script>");
        assertThat(content).doesNotContain("id=\"theme-toggle\"");
    }

    @Test
    void execute_generates_markdown_when_format_is_markdown() throws Exception {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "markdown");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        mojo.execute();

        Path generatedFile = findGeneratedFile(outputDir, ".md");
        String content = Files.readString(generatedFile);

        assertThat(content).contains("## Test Table");
        assertThat(content).contains("| Column A |");
        assertThat(content).contains("---");
    }

    @Test
    void execute_accepts_md_as_format_alias() throws Exception {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "md");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        mojo.execute();

        assertThat(findGeneratedFile(outputDir, ".md")).exists();
    }

    @Test
    void execute_accepts_adoc_as_format_alias() throws Exception {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "adoc");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        mojo.execute();

        assertThat(findGeneratedFile(outputDir, ".adoc")).exists();
    }

    @Test
    void execute_fails_when_format_is_invalid() throws IOException {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "invalid-format");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Unknown format");
    }

    @Test
    void execute_uses_builtin_template_when_no_template_directory_provided() throws Exception {
        Path inputDir = setupInputDirectory(tempDir);
        Path outputDir = tempDir.resolve("out");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "asciidoc");
        setField(mojo, "inputDirectory", inputDir.toFile());
        setField(mojo, "outputDirectory", outputDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        mojo.execute();

        Path generatedFile = findGeneratedFile(outputDir, ".adoc");
        String content = Files.readString(generatedFile);

        assertThat(content).startsWith("==");
        assertThat(content).contains("[%header%autowidth,cols=");
        assertThat(content).contains("|===");
    }

    private Path setupInputDirectory(Path parent) throws IOException {
        Path inputDir = parent.resolve("input");
        Files.createDirectories(inputDir);
        Files.writeString(inputDir.resolve("TABLETEST-test.yaml"), """
            "className": "TestClass"
            "slug": "test-class"
            "title": "Test Class"
            "tableTests":
              - "path": "TABLETEST-test-table.yaml"
                "methodName": "testTable"
                "slug": "test-table"
            """);
        Files.writeString(inputDir.resolve("TABLETEST-test-table.yaml"), """
            "title": "Test Table"
            "headers":
            - "value": "Column A"
            "rows": []
            """);
        return inputDir;
    }

    private Path setupCustomTemplateDirectory(Path parent) throws IOException {
        Path templateDir = parent.resolve("templates");
        Files.createDirectories(templateDir);
        Files.writeString(templateDir.resolve("table.adoc.peb"), """
            = CUSTOM HEADER
            == {{ title }}
            Custom template content
            = CUSTOM FOOTER
            """);
        return templateDir;
    }

    private Path findGeneratedFile(Path outputDir, String extension) throws IOException {
        try (var files = Files.walk(outputDir)) {
            List<Path> matches =
                    files.filter(p -> p.toString().endsWith(extension)).toList();
            return matches.stream()
                    .filter(path -> !path.getFileName().toString().startsWith("index."))
                    .findFirst()
                    .orElseGet(() -> matches.stream().findFirst().orElseThrow());
        }
    }

    @Test
    void execute_merges_several_input_directories_into_one_report() throws Exception {
        Path core = setupModuleInput("core-module", "org.example.core.ParserTest", "parser-test");
        Path junit = setupModuleInput("junit-module", "org.example.junit.SlugifyTest", "slugify-test");
        Path outDir = tempDir.resolve("merged");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "markdown");
        setField(mojo, "inputDirectories", new File[] {core.toFile(), junit.toFile()});
        setField(mojo, "outputDirectory", outDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        mojo.execute();

        assertThat(outDir.resolve("core/parser-test/rule.md")).exists();
        assertThat(outDir.resolve("junit/slugify-test/rule.md")).exists();
    }

    @Test
    void execute_skips_a_configured_input_directory_that_does_not_exist() throws Exception {
        Path core = setupModuleInput("core-module", "org.example.core.ParserTest", "parser-test");
        Path outDir = tempDir.resolve("partial");

        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "markdown");
        setField(mojo, "inputDirectories", new File[] {
            core.toFile(), tempDir.resolve("never-built").toFile()
        });
        setField(mojo, "outputDirectory", outDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        mojo.execute();

        assertThat(outDir.resolve("parser-test/rule.md")).exists();
    }

    @Test
    void execute_fails_when_no_configured_input_directory_exists() {
        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "markdown");
        setField(mojo, "inputDirectories", new File[] {
            tempDir.resolve("missing-one").toFile(),
            tempDir.resolve("missing-two").toFile()
        });
        setField(mojo, "outputDirectory", tempDir.resolve("out").toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("missing-one")
                .hasMessageContaining("missing-two");
    }

    @Test
    void execute_compares_the_run_with_the_run_before_and_each_failed_run() throws Exception {
        Path outDir = tempDir.resolve("compared");
        ReportMojo mojo = comparingMojo(setupModuleInput("before", "org.example.PriceTest", "price-test"), outDir);
        setField(mojo, "beforeName", "main at 1a2b3c4");
        setField(
                mojo,
                "failedRuns",
                List.of(
                        setupModuleInput("failed-1", "org.example.PriceTest", "price-test")
                                .toFile(),
                        setupModuleInput("failed-2", "org.example.PriceTest", "price-test")
                                .toFile()));

        mojo.execute();

        assertThat(outDir.resolve("what-changed.html"))
                .content()
                .contains("Nothing changed", "Compared with main at 1a2b3c4");
    }

    @Test
    void execute_fails_when_the_run_before_does_not_exist() throws Exception {
        ReportMojo mojo = comparingMojo(tempDir.resolve("typo"), tempDir.resolve("compared"));

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("The directory of an earlier run does not exist")
                .hasMessageContaining("typo");
    }

    private ReportMojo comparingMojo(Path before, Path outDir) throws IOException {
        ReportMojo mojo = new ReportMojo();
        setField(mojo, "format", "html");
        setField(
                mojo,
                "inputDirectory",
                setupModuleInput("now", "org.example.PriceTest", "price-test").toFile());
        setField(mojo, "outputDirectory", outDir.toFile());
        setField(mojo, "baseDirectory", tempDir.toFile());
        setField(mojo, "before", before.toFile());
        return mojo;
    }

    /** One module's TableTest output: a single class with a single table. */
    private Path setupModuleInput(String module, String className, String slug) throws IOException {
        Path inputDir = tempDir.resolve(module);
        Path classDir = inputDir.resolve(className);
        Files.createDirectories(classDir);
        Files.writeString(classDir.resolve("TABLETEST-" + slug + ".yaml"), """
            "className": "%s"
            "slug": "%s"
            "title": "%s"
            "tableTests":
              - "path": "TABLETEST-rule.yaml"
                "methodName": "rule"
                "slug": "rule"
            """.formatted(className, slug, slug));
        Files.writeString(classDir.resolve("TABLETEST-rule.yaml"), """
            "title": "Rule"
            "headers":
            - "value": "Column A"
            "rows": []
            """);
        return inputDir;
    }

    /** Sets a mojo parameter, whether the goal declares it itself or inherits it from the shared base. */
    private static void setField(Object target, String fieldName, Object value) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field f = type.getDeclaredField(fieldName);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                // declared further up the hierarchy
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
        throw new IllegalArgumentException("No mojo parameter named " + fieldName);
    }
}
