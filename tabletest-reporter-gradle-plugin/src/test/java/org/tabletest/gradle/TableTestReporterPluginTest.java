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
package org.tabletest.gradle;

import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.WriteProperties;
import org.gradle.testfixtures.ProjectBuilder;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TableTestReporterPluginTest {

    @TempDir
    Path projectDir;

    private Project project;
    private Path buildDir;

    @BeforeEach
    void setUp() {
        project = ProjectBuilder.builder().withProjectDir(projectDir.toFile()).build();
        project.getPluginManager().apply(TableTestReporterPlugin.class);
        buildDir = project.getLayout().getBuildDirectory().get().getAsFile().toPath();
    }

    private TableTestReporterExtension extension() {
        return project.getExtensions().getByType(TableTestReporterExtension.class);
    }

    private ReportTableTestsTask reportTask() {
        return (ReportTableTestsTask) project.getTasks().getByName("reportTableTests");
    }

    private ListFormatsTask listFormatsTask() {
        return (ListFormatsTask) project.getTasks().getByName("listTableTestReportFormats");
    }

    private org.gradle.api.tasks.testing.Test testTask() {
        return (org.gradle.api.tasks.testing.Test) project.getTasks().getByName("test");
    }

    private Path outputDir() {
        return buildDir.resolve("generated-docs").resolve("tabletest");
    }

    @Test
    void reportTask_generates_output_from_minimal_yaml() throws IOException {
        Path inputRoot = buildDir.resolve("junit-jupiter");
        Path testClassDir = inputRoot.resolve("org.example.CalendarTest");
        Path tableDir = testClassDir.resolve("leapYearRules(java.time.Year, boolean)");
        Files.createDirectories(tableDir);

        Files.writeString(testClassDir.resolve("TABLETEST-calendar-test.yaml"), """
            "className": "org.example.CalendarTest"
            "slug": "calendar-test"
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

        reportTask().run();

        assertThat(outputDir().resolve("index.adoc")).exists();
        assertThat(outputDir().resolve("calendar-test")).isDirectory();
        assertThat(outputDir().resolve("calendar-test").resolve("leap-year-rules.adoc"))
                .exists();
    }

    @Test
    void reportTask_uses_custom_template_when_template_dir_provided() throws IOException {
        setupInputDirectory(buildDir);
        Path templateDir = setupCustomTemplateDirectory(projectDir);
        extension().getTemplateDir().set(templateDir.toFile());

        reportTask().run();

        String content = Files.readString(findGeneratedTableFile(outputDir(), ".adoc"));
        assertThat(content).contains("CUSTOM HEADER");
        assertThat(content).contains("Custom template content");
        assertThat(content).contains("CUSTOM FOOTER");
        assertThat(content).doesNotContain("[%header%autowidth,cols=");
    }

    @Test
    void reportTask_fails_when_template_directory_does_not_exist() throws IOException {
        setupInputDirectory(buildDir);
        extension().getTemplateDir().set(projectDir.resolve("nonexistent").toFile());

        assertThatThrownBy(() -> reportTask().run()).hasMessageContaining("Template directory does not exist");
    }

    @Test
    void reportTask_fails_when_template_directory_is_not_a_directory() throws IOException {
        setupInputDirectory(buildDir);
        Path notADirectory = projectDir.resolve("file.txt");
        Files.writeString(notADirectory, "not a directory");
        extension().getTemplateDir().set(notADirectory.toFile());

        assertThatThrownBy(() -> reportTask().run()).hasMessageContaining("Template path is not a directory");
    }

    @Test
    void reportTask_adds_the_site_settings_to_every_html_page() throws IOException {
        setupInputDirectory(buildDir);
        extension().getFormat().set("html");
        extension().getSiteStylesheets().add("/site/site.css");
        extension().getSiteScripts().add("/site/site.js");
        extension().getThemeToggle().set(false);
        extension()
                .getSiteHeader()
                .set(Files.writeString(projectDir.resolve("header.html"), "<nav>Site</nav>")
                        .toFile());

        reportTask().run();

        String content = Files.readString(outputDir().resolve("index.html"));
        assertThat(content).contains("<nav>Site</nav>");
        assertThat(content).contains("<link rel=\"stylesheet\" href=\"/site/site.css\">");
        assertThat(content).contains("<script src=\"/site/site.js\" defer></script>");
        assertThat(content).doesNotContain("id=\"theme-toggle\"");
    }

    @Test
    void reportTask_generates_markdown_when_format_is_markdown() throws IOException {
        setupInputDirectory(buildDir);
        extension().getFormat().set("markdown");

        reportTask().run();

        String content = Files.readString(findGeneratedTableFile(outputDir(), ".md"));
        assertThat(content).contains("## Test Table");
        assertThat(content).contains("| Column A |");
        assertThat(content).contains("---");
    }

    @Test
    void reportTask_accepts_md_as_format_alias() throws IOException {
        setupInputDirectory(buildDir);
        extension().getFormat().set("md");

        reportTask().run();

        assertThat(findGeneratedIndexFile(outputDir(), ".md")).exists();
    }

    @Test
    void reportTask_accepts_adoc_as_format_alias() throws IOException {
        setupInputDirectory(buildDir);
        extension().getFormat().set("adoc");

        reportTask().run();

        assertThat(findGeneratedIndexFile(outputDir(), ".adoc")).exists();
    }

    @Test
    void reportTask_fails_when_format_is_invalid() throws IOException {
        setupInputDirectory(buildDir);
        extension().getFormat().set("invalid-format");

        assertThatThrownBy(() -> reportTask().run()).hasMessageContaining("Unknown format");
    }

    @Test
    void reportTask_uses_builtin_template_when_no_template_dir_provided() throws IOException {
        setupInputDirectory(buildDir);

        reportTask().run();

        String content = Files.readString(findGeneratedTableFile(outputDir(), ".adoc"));
        assertThat(content).startsWith("==");
        assertThat(content).contains("[%header%autowidth,cols=");
        assertThat(content).contains("|===");
    }

    @Test
    void reportTask_tracks_default_input_yaml_as_task_inputs() throws IOException {
        setupInputDirectory(buildDir);

        assertThat(trackedSourceFileNames()).contains("TABLETEST-calendar-test.yaml", "TABLETEST-test.yaml");
    }

    @Test
    void reportTask_tracks_junit_output_dir_yaml_as_task_inputs() throws IOException {
        Path junitDir = projectDir.resolve("custom-junit-output");
        Files.createDirectories(junitDir);
        Files.writeString(junitDir.resolve("TABLETEST-custom.yaml"), "\"title\": \"Custom\"\n");
        reportTask().getJunitOutputDir().set("custom-junit-output");

        assertThat(trackedSourceFileNames()).contains("TABLETEST-custom.yaml");
    }

    @Test
    void reportTask_runs_after_test_tasks() {
        project.getPluginManager().apply("java");

        Set<org.gradle.api.Task> ordering =
                Set.copyOf(reportTask().getMustRunAfter().getDependencies(reportTask()));

        assertThat(ordering).contains(testTask());
    }

    @Test
    void reportTask_tracks_the_include_files_the_sidecar_names_as_task_inputs() throws IOException {
        Files.createDirectories(projectDir.resolve("site"));
        Files.writeString(projectDir.resolve("site/header.html"), "<nav>Site</nav>");
        Files.writeString(projectDir.resolve("tabletest-reporter.yaml"), """
            site:
              header: site/header.html
              footer: site/missing.html
            """);

        Set<String> tracked = reportTask().getConfigFileInput().getFiles().stream()
                .map(java.io.File::getName)
                .collect(Collectors.toSet());

        assertThat(tracked).containsExactlyInAnyOrder("tabletest-reporter.yaml", "header.html");
    }

    @Test
    void reportTask_tracks_inputs_from_tasks_that_produce_site_files() {
        TaskProvider<WriteProperties> generator = project.getTasks().register("writeSiteFile", WriteProperties.class);
        generator.configure(task -> task.getDestinationFile()
                .set(project.getLayout().getBuildDirectory().file("header.html")));
        extension().getSiteHeader().set(generator.flatMap(WriteProperties::getDestinationFile));

        assertThat(reportTask().getTaskDependencies().getDependencies(reportTask()))
                .extracting(Task::getName)
                .contains(generator.getName());
    }

    private Set<String> trackedSourceFileNames() {
        return reportTask().getSourceYamlFiles().getFiles().stream()
                .map(java.io.File::getName)
                .collect(Collectors.toSet());
    }

    @Test
    void listFormatsTask_is_registered() {
        assertThat(listFormatsTask()).isNotNull();
    }

    @Test
    void listFormatsTask_executes_successfully() {
        listFormatsTask().run();
    }

    @Test
    void listFormatsTask_executes_with_custom_template_dir() throws IOException {
        Path templateDir = setupCustomTemplateDirectory(projectDir);
        extension().getTemplateDir().set(templateDir.toFile());

        listFormatsTask().run();
    }

    @Test
    void listFormatsTask_handles_invalid_template_dir_gracefully() {
        extension().getTemplateDir().set(projectDir.resolve("nonexistent").toFile());

        listFormatsTask().run();
    }

    @Test
    void listFormatsTask_handles_template_dir_that_is_file() throws IOException {
        Path notADirectory = projectDir.resolve("file.txt");
        Files.writeString(notADirectory, "not a directory");
        extension().getTemplateDir().set(notADirectory.toFile());

        listFormatsTask().run();
    }

    @Test
    void plugin_adds_tabletest_reporter_junit_to_testImplementation() {
        project.getPluginManager().apply("java");

        Set<String> dependencyNotations =
                project.getConfigurations().getByName("testImplementation").getDependencies().stream()
                        .map(TableTestReporterPluginTest::formatDependency)
                        .collect(Collectors.toSet());

        assertThat(dependencyNotations)
                .anyMatch(notation -> notation.startsWith("org.tabletest:tabletest-reporter-junit:"));
    }

    @Test
    void plugin_sets_autodetection_system_property_on_test_task() {
        project.getPluginManager().apply("java");

        Object propertyValue = testTask().getSystemProperties().get("junit.jupiter.extensions.autodetection.enabled");

        assertThat(propertyValue).isEqualTo("true");
    }

    private static String formatDependency(Dependency dependency) {
        return dependency.getGroup() + ":" + dependency.getName() + ":" + dependency.getVersion();
    }

    @Test
    void reportTask_merges_several_input_dirs_into_one_report() throws IOException {
        Path core = setupModuleInput("core-module", "org.example.core.ParserTest", "parser-test");
        Path junit = setupModuleInput("junit-module", "org.example.junit.SlugifyTest", "slugify-test");
        extension().getInputDirs().from(core.toFile(), junit.toFile());
        extension().getFormat().set("markdown");

        reportTask().run();

        assertThat(outputDir().resolve("core/parser-test/rule.md")).exists();
        assertThat(outputDir().resolve("junit/slugify-test/rule.md")).exists();
    }

    @Test
    void reportTask_skips_an_input_dir_that_does_not_exist() throws IOException {
        Path core = setupModuleInput("core-module", "org.example.core.ParserTest", "parser-test");
        extension()
                .getInputDirs()
                .from(core.toFile(), projectDir.resolve("never-built").toFile());
        extension().getFormat().set("markdown");

        reportTask().run();

        assertThat(outputDir().resolve("parser-test/rule.md")).exists();
    }

    @Test
    void reportTask_fails_when_no_configured_input_dir_exists() {
        extension()
                .getInputDirs()
                .from(
                        projectDir.resolve("missing-one").toFile(),
                        projectDir.resolve("missing-two").toFile());

        assertThatThrownBy(() -> reportTask().run())
                .hasMessageContaining("missing-one")
                .hasMessageContaining("missing-two");
    }

    @Test
    void reportTask_tracks_configured_input_dirs_yaml_as_task_inputs() throws IOException {
        Path core = setupModuleInput("core-module", "org.example.core.ParserTest", "parser-test");
        extension().getInputDirs().from(core.toFile());

        assertThat(trackedSourceFileNames()).contains("TABLETEST-rule.yaml");
    }

    @Test
    void reportTask_compares_the_run_with_the_run_before_and_each_failed_run() throws IOException {
        compareWith(setupModuleInput("before", "org.example.PriceTest", "price-test"));
        extension().getBeforeName().set("main at 1a2b3c4");
        extension()
                .getFailedRuns()
                .from(
                        setupModuleInput("failed-1", "org.example.PriceTest", "price-test"),
                        setupModuleInput("failed-2", "org.example.PriceTest", "price-test"));

        reportTask().run();

        assertThat(outputDir().resolve("what-changed.html"))
                .content()
                .contains("Nothing changed", "Compared with main at 1a2b3c4");
        assertThat(reportTask().getFailedRunOrder()).containsExactly("failed-1", "failed-2");
    }

    @Test
    void reportTask_fails_when_the_run_before_does_not_exist() throws IOException {
        compareWith(projectDir.resolve("typo"));

        assertThatThrownBy(() -> reportTask().run())
                .hasMessageContaining("The directory of an earlier run does not exist")
                .hasMessageContaining("typo");
    }

    @Test
    void reportTask_takes_the_earlier_runs_from_the_command_line() throws IOException {
        setupModuleInput("now", "org.example.PriceTest", "price-test");
        setupModuleInput("before", "org.example.PriceTest", "price-test");
        setupModuleInput("failed-1", "org.example.PriceTest", "price-test");
        setupModuleInput("failed-2", "org.example.PriceTest", "price-test");
        Files.writeString(projectDir.resolve("settings.gradle"), "rootProject.name = 'prices'");
        Files.writeString(projectDir.resolve("build.gradle"), """
            plugins { id 'org.tabletest.reporter' }
            tableTestReporter {
                format = 'html'
                inputDir = file('now')
            }
            """);

        BuildResult result = GradleRunner.create()
                .withProjectDir(projectDir.toFile())
                .withPluginClasspath()
                .withArguments(
                        "reportTableTests",
                        "--before=before",
                        "--before-name=main at 1a2b3c4",
                        "--failed-run=failed-1",
                        "--failed-run=failed-2")
                .build();

        assertThat(result.task(":reportTableTests").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
        assertThat(outputDir().resolve("what-changed.html"))
                .content()
                .contains("Nothing changed", "Compared with main at 1a2b3c4");
    }

    private void compareWith(Path before) throws IOException {
        extension().getFormat().set("html");
        extension().getInputDirs().from(setupModuleInput("now", "org.example.PriceTest", "price-test"));
        extension().getBefore().set(before.toFile());
    }

    /** One module's TableTest output: a single class with a single table. */
    private Path setupModuleInput(String module, String className, String slug) throws IOException {
        Path inputDir = projectDir.resolve(module);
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

    private Path setupInputDirectory(Path buildDir) throws IOException {
        Path inputRoot = buildDir.resolve("junit-jupiter");
        Path testClassDir = inputRoot.resolve("org.example.CalendarTest");
        Files.createDirectories(testClassDir);

        Files.writeString(testClassDir.resolve("TABLETEST-calendar-test.yaml"), """
            "className": "org.example.CalendarTest"
            "slug": "calendar-test"
            "title": "Test Table Class"
            "tableTests":
              - "path": "TABLETEST-test.yaml"
                "methodName": "test"
                "slug": "test"
            """);

        Files.writeString(testClassDir.resolve("TABLETEST-test.yaml"), """
            "title": "Test Table"
            "headers":
            - "value": "Column A"
            "rows": []
            """);
        return inputRoot;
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

    private Path findGeneratedTableFile(Path outputDir, String extension) throws IOException {
        try (var files = Files.walk(outputDir)) {
            return files.filter(p -> p.toString().endsWith(extension))
                    .filter(p -> !p.getFileName().toString().startsWith("index."))
                    .findFirst()
                    .orElseThrow();
        }
    }

    private Path findGeneratedIndexFile(Path outputDir, String extension) throws IOException {
        try (var files = Files.walk(outputDir)) {
            return files.filter(p -> p.getFileName().toString().equals("index" + extension))
                    .findFirst()
                    .orElseThrow();
        }
    }
}
