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
package org.tabletest.cli;

import org.tabletest.reporter.EarlierRuns;
import org.tabletest.reporter.FormatLister;
import org.tabletest.reporter.InputDirectories;
import org.tabletest.reporter.InputDirectoryResolver;
import org.tabletest.reporter.ReportConfigFile;
import org.tabletest.reporter.ReportConfiguration;
import org.tabletest.reporter.ReportConfigurationResolver;
import org.tabletest.reporter.ReportOptions;
import org.tabletest.reporter.ReportResult;
import org.tabletest.reporter.SiteChromeOptions;
import org.tabletest.reporter.TableTestReporter;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.Callable;

@Command(
        name = "tabletest-reporter",
        description = "Generate HTML, AsciiDoc or Markdown documentation from TableTest YAML outputs.",
        mixinStandardHelpOptions = true,
        version = {"tabletest-reporter CLI"})
public final class TableTestReporterCli implements Callable<Integer> {

    @Option(
            names = {"-l", "--list-formats"},
            description = "List all available output formats and exit")
    private boolean listFormats;

    @Option(
            names = {"-f", "--format"},
            description = "Report format: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE})",
            defaultValue = "asciidoc")
    private String format;

    @Option(
            names = {"-i", "--input"},
            description = "Input directory containing TableTest YAML files (default: auto-detect or "
                    + "<buildDir>/junit-jupiter). Repeat to merge several modules into one report")
    private List<String> inputDirArgs;

    @Option(
            names = {"-o", "--output"},
            description = "Output directory for generated documentation (default: <buildDir>/generated-docs/tabletest)",
            defaultValue = "")
    private String outputDirArg;

    @Option(
            names = {"-t", "--template-dir"},
            description = "Custom template directory for overriding built-in templates")
    private String templateDirArg;

    @Option(
            names = {"--index-depth"},
            description = "Levels to show in index files (1=immediate children, 'infinite'=all). Default: infinite",
            defaultValue = "infinite")
    private String indexDepthArg;

    @Option(
            names = {"-s", "--single-file"},
            description = "Assemble the whole report into one self-contained file (html format only)")
    private boolean singleFile;

    @Option(
            names = {"-c", "--config"},
            description = "Report configuration file with spec title, intro, feature order and "
                    + "publish selection (default: ./tabletest-reporter.yaml)")
    private String configFileArg;

    @Option(
            names = {"--generated-at"},
            description = "Instant to stamp the report with, in ISO-8601 (for example "
                    + "2026-07-20T14:32:09Z). Default: the clock when the report runs. Pass the "
                    + "build's SOURCE_DATE_EPOCH here for a report that is the same bytes every run")
    private String generatedAtArg;

    @Option(
            names = {"--site-stylesheet"},
            description = "Address of a stylesheet of the site that hosts the HTML report, loaded on every page. "
                    + "Repeat for several. A relative address resolves against the report root. "
                    + "Replaces site.stylesheets in the config file")
    private List<String> siteStylesheets;

    @Option(
            names = {"--site-script"},
            description = "Address of a script of the site that hosts the HTML report, loaded at the end of every "
                    + "page. Repeat for several. A relative address resolves against the report root. "
                    + "Replaces site.scripts in the config file")
    private List<String> siteScripts;

    @Option(
            names = {"--site-head"},
            description = "A file of plain HTML to insert at the end of the head of every HTML page. "
                    + "Relative to the working directory. Replaces site.head in the config file")
    private Path siteHead;

    @Option(
            names = {"--site-header"},
            description = "A file of plain HTML to insert at the start of the body of every HTML page. "
                    + "Relative to the working directory. Replaces site.header in the config file")
    private Path siteHeader;

    @Option(
            names = {"--site-footer"},
            description = "A file of plain HTML to insert at the end of the body of every HTML page. "
                    + "Relative to the working directory. Replaces site.footer in the config file")
    private Path siteFooter;

    @Option(
            names = {"--theme-toggle"},
            negatable = true,
            description = "Keep (--theme-toggle) or leave out (--no-theme-toggle) the light/dark button of the "
                    + "HTML report; leave it out for a site that brings its own. "
                    + "Replaces site.themeToggle in the config file")
    private Boolean themeToggle;

    @Option(
            names = {"--before"},
            description = "Directory with the TableTest YAML files of a test run from before your work. Adds the "
                    + "page 'What changed' to the HTML report: the new, changed and removed rows since then")
    private Path before;

    @Option(
            names = {"--before-name"},
            description = "What to call the run of --before, such as 'main at 1a2b3c4'. "
                    + "The page 'What changed' then says what it compares with")
    private String beforeName;

    @Option(
            names = {"--failed-run"},
            description = "Directory with the TableTest YAML files of a failed test run of your work, so the page "
                    + "'What changed' shows what the old code gave for a new row. Needs --before. "
                    + "Repeat for several, the earliest run first")
    private List<Path> failedRuns;

    public static void main(String[] args) {
        int exit = new CommandLine(new TableTestReporterCli()).execute(args);
        System.exit(exit);
    }

    @Override
    public Integer call() {
        if (listFormats) {
            Path templateDir = resolveTemplateDirLenient();
            String formats = FormatLister.listFormats(templateDir);
            System.out.println(formats);
            return 0;
        }

        try {
            final Path buildDir = resolveBuildDir();
            final Path out = outputDirArg == null || outputDirArg.isBlank()
                    ? buildDir.resolve("generated-docs").resolve("tabletest")
                    : Path.of(outputDirArg);

            List<Path> in = resolveInputDirectories();
            if (in.isEmpty()) {
                return 2;
            }

            ReportConfiguration config = ReportConfigurationResolver.resolve(new ReportOptions(
                    format,
                    rawTemplateDir(),
                    indexDepthArg,
                    singleFile,
                    resolveConfigFile(),
                    parsedGeneratedAt(),
                    new SiteChromeOptions(siteStylesheets, siteScripts, themeToggle, siteHead, siteHeader, siteFooter),
                    new EarlierRuns(before, beforeName, failedRuns)));
            ReportResult result = new TableTestReporter(config).report(in, out);
            if (result.filesGenerated() == 0) {
                System.err.println(result.message());
            } else {
                System.out.printf("Generated %d documentation file(s)%n", result.filesGenerated());
            }
            return 0;
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            return 2;
        } catch (Exception e) {
            System.err.printf("Failed to generate report: %s%n", e.getMessage());
            return 1;
        }
    }

    /**
     * The directories to report from: several given ones merged into one report (a module that does
     * not exist is skipped with a warning), a single given one, or the auto-detected default.
     * Reports the failure on standard error and answers empty when there is nothing to read.
     */
    private List<Path> resolveInputDirectories() {
        List<String> given = inputDirArgs == null
                ? List.of()
                : inputDirArgs.stream().filter(arg -> !arg.isBlank()).toList();
        if (given.size() > 1) {
            InputDirectories inputs =
                    InputDirectories.resolve(given.stream().map(Path::of).toList(), Path.of("."));
            if (inputs.isEmpty()) {
                System.err.println(inputs.formatMissingInputMessage());
                return List.of();
            }
            if (!inputs.missing().isEmpty()) {
                System.err.println(inputs.formatSkippedInputMessage());
            }
            return inputs.present();
        }
        Path configuredInput = given.isEmpty() ? null : Path.of(given.getFirst());
        InputDirectoryResolver.Result inputResult =
                InputDirectoryResolver.resolve(configuredInput, null, Path.of("."), null);
        Path in = inputResult.path();
        if (in == null || !Files.exists(in)) {
            System.err.println(inputResult.formatMissingInputMessage());
            return List.of();
        }
        return List.of(in);
    }

    private Path resolveConfigFile() {
        return configFileArg == null || configFileArg.isBlank()
                ? Path.of(ReportConfigFile.DEFAULT_FILE_NAME)
                : Path.of(configFileArg);
    }

    /** The instant the build pinned, or null to read the clock. A value that is not an instant fails the run. */
    private Instant parsedGeneratedAt() {
        if (generatedAtArg == null || generatedAtArg.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(generatedAtArg.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid generated-at instant: '" + generatedAtArg
                    + "'. Expected ISO-8601, for example " + "2026-07-20T14:32:09Z.");
        }
    }

    private Path rawTemplateDir() {
        if (templateDirArg == null || templateDirArg.isBlank()) {
            return null;
        }
        return Path.of(templateDirArg);
    }

    private Path resolveTemplateDirLenient() {
        if (templateDirArg == null || templateDirArg.isBlank()) {
            return null;
        }

        Path templateDir = Path.of(templateDirArg);
        if (!Files.exists(templateDir) || !Files.isDirectory(templateDir)) {
            return null;
        }

        return templateDir;
    }

    private static Path resolveBuildDir() {
        Path mavenTarget = Path.of("target");
        if (Files.isDirectory(mavenTarget)) return mavenTarget;
        Path gradleBuild = Path.of("build");
        if (Files.isDirectory(gradleBuild)) return gradleBuild;
        // Fallback to Maven-style if neither exists
        return mavenTarget;
    }
}
