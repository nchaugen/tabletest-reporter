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

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.ConfigurableFileTree;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.FileTree;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.*;
import org.gradle.api.tasks.options.Option;
import org.jetbrains.annotations.Nullable;
import org.tabletest.reporter.EarlierRuns;
import org.tabletest.reporter.InputDirectories;
import org.tabletest.reporter.InputDirectoryResolver;
import org.tabletest.reporter.JunitDirParser;
import org.tabletest.reporter.JunitPropertiesReader;
import org.tabletest.reporter.ReportConfigFile;
import org.tabletest.reporter.ReportConfiguration;
import org.tabletest.reporter.ReportConfigurationResolver;
import org.tabletest.reporter.ReportOptions;
import org.tabletest.reporter.ReportResult;
import org.tabletest.reporter.SiteChromeOptions;
import org.tabletest.reporter.TableTestReporter;

import javax.inject.Inject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;

/**
 * Gradle task for generating documentation from TableTest YAML outputs.
 * <p>
 * Reads YAML files produced by the TableTest JUnit extension and generates
 * human-readable documentation in HTML, AsciiDoc or Markdown format.
 */
@CacheableTask
public abstract class ReportTableTestsTask extends DefaultTask {

    private final ObjectFactory objects;
    private final Property<String> format;
    private final DirectoryProperty inputDir;
    private final ConfigurableFileCollection inputDirs;
    private final DirectoryProperty outputDir;
    private final DirectoryProperty templateDir;
    private final Property<String> junitOutputDir;
    private final Property<String> indexDepth;
    private final Property<String> generatedAt;
    private final RegularFileProperty configFile;
    private final ListProperty<String> siteStylesheets;
    private final ListProperty<String> siteScripts;
    private final Property<Boolean> themeToggle;
    private final RegularFileProperty siteHead;
    private final RegularFileProperty siteHeader;
    private final RegularFileProperty siteFooter;
    private final DirectoryProperty before;
    private final Property<String> beforeName;
    private final ConfigurableFileCollection failedRuns;
    private final DirectoryProperty projectDir;
    private final DirectoryProperty defaultInputDir;
    private final ConfigurableFileCollection sourceYamlFiles;
    private final ConfigurableFileCollection configFileInput;

    /**
     * Creates a new task instance with default configuration.
     */
    @Inject
    public ReportTableTestsTask() {
        this.objects = getProject().getObjects();
        this.format = objects.property(String.class);
        this.inputDir = objects.directoryProperty();
        this.inputDirs = objects.fileCollection();
        this.outputDir = objects.directoryProperty();
        this.templateDir = objects.directoryProperty();
        this.junitOutputDir = objects.property(String.class);
        this.indexDepth = objects.property(String.class);
        this.generatedAt = objects.property(String.class);
        this.configFile = objects.fileProperty();
        this.siteStylesheets = objects.listProperty(String.class);
        this.siteScripts = objects.listProperty(String.class);
        this.themeToggle = objects.property(Boolean.class);
        this.siteHead = objects.fileProperty();
        this.siteHeader = objects.fileProperty();
        this.siteFooter = objects.fileProperty();
        this.before = objects.directoryProperty();
        this.beforeName = objects.property(String.class);
        this.failedRuns = objects.fileCollection();
        this.projectDir = objects.directoryProperty();
        this.defaultInputDir = objects.directoryProperty();
        this.sourceYamlFiles = objects.fileCollection();
        this.sourceYamlFiles.from((Callable<List<FileTree>>) this::candidateYamlTrees);
        this.configFileInput = objects.fileCollection();
        this.configFileInput.from((Callable<List<java.io.File>>) this::existingConfigFile);
        setGroup("documentation");
        setDescription("Generates HTML, AsciiDoc or Markdown documentation from TableTest YAML outputs");
    }

    /**
     * Returns the output format property.
     *
     * @return property for specifying output format (html, asciidoc or markdown)
     */
    @org.gradle.api.tasks.Optional
    @Input
    public Property<String> getFormat() {
        return format;
    }

    /**
     * Returns the input directory property.
     *
     * @return property for directory containing TableTest YAML files
     */
    @org.gradle.api.tasks.Optional
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public DirectoryProperty getInputDir() {
        return inputDir;
    }

    /**
     * Returns the input directories merged into one report, for a multi-project build publishing a
     * single spec. Overrides {@link #getInputDir()} when it holds anything; a directory that does
     * not exist is skipped with a warning, so a subproject that has not been built does not fail
     * the report.
     *
     * @return file collection of directories containing TableTest YAML files
     */
    @Internal
    public ConfigurableFileCollection getInputDirs() {
        return inputDirs;
    }

    /**
     * Returns the output directory property.
     *
     * @return property for directory where generated documentation will be written
     */
    @OutputDirectory
    public DirectoryProperty getOutputDir() {
        return outputDir;
    }

    /**
     * Returns the template directory property.
     *
     * @return property for optional custom template directory
     */
    @org.gradle.api.tasks.Optional
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public DirectoryProperty getTemplateDir() {
        return templateDir;
    }

    /**
     * Returns the JUnit output directory property.
     *
     * @return property for overriding the default JUnit XML output directory
     */
    @org.gradle.api.tasks.Optional
    @Input
    public Property<String> getJunitOutputDir() {
        return junitOutputDir;
    }

    /**
     * Returns the index depth property.
     *
     * @return property for specifying how many levels to show in index files (1, 2, ..., or "infinite")
     */
    @org.gradle.api.tasks.Optional
    @Input
    public Property<String> getIndexDepth() {
        return indexDepth;
    }

    /**
     * Returns the generated-at property.
     *
     * @return property for the ISO-8601 instant to stamp the report with, unset to read the clock
     */
    @org.gradle.api.tasks.Optional
    @Input
    public Property<String> getGeneratedAt() {
        return generatedAt;
    }

    /**
     * Returns the addresses of the stylesheets of the site that hosts the HTML report.
     *
     * @return property for the site's stylesheet addresses, empty to follow the config file
     */
    @Input
    public ListProperty<String> getSiteStylesheets() {
        return siteStylesheets;
    }

    /**
     * Returns the addresses of the scripts of the site that hosts the HTML report.
     *
     * @return property for the site's script addresses, empty to follow the config file
     */
    @Input
    public ListProperty<String> getSiteScripts() {
        return siteScripts;
    }

    /**
     * Returns whether the HTML report keeps its light/dark button.
     *
     * @return property for keeping the report's mode button, unset to follow the config file
     */
    @org.gradle.api.tasks.Optional
    @Input
    public Property<Boolean> getThemeToggle() {
        return themeToggle;
    }

    /**
     * Returns the file of plain HTML to insert at the end of the head of every HTML page.
     * {@code @InputFiles} allows a missing file, which the reporter handles with a warning.
     *
     * @return property for the file, unset to follow the config file
     */
    @org.gradle.api.tasks.Optional
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public RegularFileProperty getSiteHead() {
        return siteHead;
    }

    /**
     * Returns the file of plain HTML to insert at the start of the body of every HTML page.
     *
     * @return property for the file, unset to follow the config file
     */
    @org.gradle.api.tasks.Optional
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public RegularFileProperty getSiteHeader() {
        return siteHeader;
    }

    /**
     * Returns the file of plain HTML to insert at the end of the body of every HTML page.
     *
     * @return property for the file, unset to follow the config file
     */
    @org.gradle.api.tasks.Optional
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public RegularFileProperty getSiteFooter() {
        return siteFooter;
    }

    /**
     * Returns the directory with the results of a test run from before the work. The HTML report
     * then gets the page <em>What changed</em>. {@code @InputFiles} allows a missing directory,
     * which the reporter refuses with a message that names it.
     *
     * @return property for the directory, unset to compare nothing
     */
    @org.gradle.api.tasks.Optional
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public DirectoryProperty getBefore() {
        return before;
    }

    /**
     * Returns what to call the run of {@link #getBefore()}, such as {@code main at 1a2b3c4}. The page
     * <em>What changed</em> then says what it compares with.
     *
     * @return property for the name, unset to show no name
     */
    @org.gradle.api.tasks.Optional
    @Input
    @Option(option = "before-name", description = "What to call the run of --before, such as 'main at 1a2b3c4'")
    public Property<String> getBeforeName() {
        return beforeName;
    }

    /**
     * Returns the directories with the results of each failed test run of the work, the earliest
     * run first. They tell what the old code gave for a new row.
     *
     * @return file collection of the directories, empty when no failed run was kept
     */
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public ConfigurableFileCollection getFailedRuns() {
        return failedRuns;
    }

    /**
     * Returns the names of the failed runs in their order. The first run with a result decides, and
     * Gradle takes no notice of the order of {@link #getFailedRuns()}.
     *
     * @return the directory names, the earliest run first
     */
    @Input
    public List<String> getFailedRunOrder() {
        return failedRuns.getFiles().stream().map(java.io.File::getName).toList();
    }

    /**
     * Sets the run to compare with from the command line.
     *
     * @param directory the directory, relative to the project directory
     */
    @Option(
            option = "before",
            description = "Directory with the TableTest results from before your work, for the page 'What changed'")
    public void compareWithRunBefore(String directory) {
        before.fileValue(projectDir.file(directory).get().getAsFile());
    }

    /**
     * Sets the failed runs from the command line.
     *
     * @param directories the directories, relative to the project directory, the earliest run first
     */
    @Option(
            option = "failed-run",
            description = "Directory with the TableTest results of a failed run of your work. Needs --before. "
                    + "Repeat for several, the earliest run first")
    public void compareWithFailedRuns(List<String> directories) {
        failedRuns.setFrom(directories);
    }

    /**
     * Records which positions replace the sidecar settings. Gradle records no file content for
     * both an unset option and a missing file, but only the unset option uses the sidecar.
     *
     * @return whether each include has an explicit override
     */
    @Input
    public Map<String, Boolean> getSiteIncludeOverrides() {
        Map<String, Boolean> overrides = new LinkedHashMap<>();
        overrides.put("head", siteHead.isPresent());
        overrides.put("header", siteHeader.isPresent());
        overrides.put("footer", siteFooter.isPresent());
        return overrides;
    }

    /**
     * Returns the report configuration file property.
     *
     * @return property for the tabletest-reporter.yaml file holding spec title, intro and feature order
     */
    @Internal
    public RegularFileProperty getConfigFile() {
        return configFile;
    }

    /**
     * Returns the configuration file as a task input when it exists, with the include files its
     * site section names, so a change to the tabletest-reporter.yaml or to one of those files
     * invalidates the cached report. Tracked separately from
     * {@link #getConfigFile()} because the conventional path is often absent, and a declared-but-
     * missing {@code @InputFile} would fail the build.
     *
     * @return file collection holding the configuration file when present, otherwise empty
     */
    @org.gradle.api.tasks.Optional
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public FileCollection getConfigFileInput() {
        return configFileInput;
    }

    /**
     * Returns the project directory property.
     *
     * @return property for the project base directory used for resolving relative paths
     */
    @Internal
    public DirectoryProperty getProjectDir() {
        return projectDir;
    }

    /**
     * Returns the default input directory property.
     *
     * @return property for the default directory containing JUnit Jupiter YAML outputs
     */
    @Internal
    public DirectoryProperty getDefaultInputDir() {
        return defaultInputDir;
    }

    /**
     * Returns the TableTest YAML files across all candidate input directories. Tracked as task
     * inputs so up-to-date checks and the build cache notice new test output even when no
     * explicit input directory is configured.
     *
     * @return file collection of the YAML files the report is generated from
     */
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public FileCollection getSourceYamlFiles() {
        return sourceYamlFiles;
    }

    private List<FileTree> candidateYamlTrees() {
        return candidateInputDirectories().stream().map(this::yamlTreeAt).toList();
    }

    /**
     * The directories the input resolution may read YAML from when no explicit input directory
     * is configured: the JUnit output directory override, the directory named in
     * junit-platform.properties, and the default build/junit-jupiter directory. An explicitly
     * configured input directory is tracked separately through {@link #getInputDir()}.
     */
    private List<Path> candidateInputDirectories() {
        List<Path> candidates = new ArrayList<>(configuredInputDirectories());
        Path baseDir = toPath(projectDir);
        if (baseDir != null) {
            JunitDirParser.parse(baseDir, junitOutputDir.getOrNull()).ifPresent(candidates::add);
            JunitPropertiesReader.resolve(baseDir).ifPresent(candidates::add);
        }
        Path defaultInput = toPath(defaultInputDir);
        if (defaultInput != null) {
            candidates.add(defaultInput);
        }
        return candidates;
    }

    /** The explicitly configured multi-directory input, empty when the task reports from a single directory. */
    private List<Path> configuredInputDirectories() {
        return inputDirs.getFiles().stream().map(java.io.File::toPath).toList();
    }

    /** The configuration file when it exists, and the existing include files it names. */
    private List<java.io.File> existingConfigFile() {
        Path path = resolvedConfigFile();
        if (path == null || !Files.isRegularFile(path)) {
            return List.of();
        }
        return java.util.stream.Stream.concat(
                        java.util.stream.Stream.of(path), ReportConfigFile.filesItNames(path).stream())
                .map(Path::toFile)
                .toList();
    }

    private @Nullable Path resolvedConfigFile() {
        return Optional.ofNullable(configFile.getOrNull())
                .map(file -> file.getAsFile().toPath())
                .orElse(null);
    }

    private FileTree yamlTreeAt(Path directory) {
        ConfigurableFileTree tree = objects.fileTree();
        tree.setDir(directory.toFile());
        tree.include("**/*.yaml");
        return tree;
    }

    /**
     * Executes the task to generate documentation from TableTest YAML files.
     *
     * @throws GradleException if input directory does not exist or report generation fails
     */
    @TaskAction
    public void run() {
        final Path defaultInput = defaultInputDir.get().getAsFile().toPath();
        final Path configuredInput = Optional.ofNullable(toPath(inputDir))
                .filter(path -> !isSamePath(path, defaultInput))
                .orElse(null);
        final Path out = outputDir.get().getAsFile().toPath();

        final Path baseDir = projectDir.get().getAsFile().toPath();
        final String junitOutputDirValue = junitOutputDir.getOrNull();
        final Path junitDir = JunitDirParser.parse(baseDir, junitOutputDirValue).orElse(null);

        List<Path> in = resolveInputDirectories(configuredInput, defaultInput, baseDir, junitDir);

        ReportConfiguration config = ReportConfigurationResolver.resolve(new ReportOptions(
                format.getOrNull(),
                toPath(templateDir),
                indexDepth.getOrNull(),
                null,
                resolvedConfigFile(),
                pinnedInstant(),
                new SiteChromeOptions(
                        siteStylesheets.getOrElse(List.of()),
                        siteScripts.getOrElse(List.of()),
                        themeToggle.getOrNull(),
                        toPath(siteHead),
                        toPath(siteHeader),
                        toPath(siteFooter)),
                new EarlierRuns(
                        toPath(before),
                        beforeName.getOrNull(),
                        failedRuns.getFiles().stream().map(java.io.File::toPath).toList())));

        try {
            ReportResult result = new TableTestReporter(config).report(in, out);
            logResult(result);
        } catch (Exception e) {
            throw new GradleException("Failed to generate TableTest report: " + e.getMessage(), e);
        }
    }

    /** The instant the build pinned, or null to read the clock. A value that is not an instant fails the build. */
    private @Nullable Instant pinnedInstant() {
        String declared = generatedAt.getOrNull();
        if (declared == null || declared.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(declared.trim());
        } catch (DateTimeParseException e) {
            throw new GradleException("Invalid generatedAt instant: '" + declared
                    + "'. Expected ISO-8601, for example 2026-07-20T14:32:09Z.");
        }
    }

    private @Nullable Path toPath(RegularFileProperty property) {
        return Optional.ofNullable(property.getOrNull())
                .map(file -> file.getAsFile().toPath())
                .orElse(null);
    }

    private @Nullable Path toPath(DirectoryProperty property) {
        return Optional.ofNullable(property)
                .filter(DirectoryProperty::isPresent)
                .map(dir -> dir.get().getAsFile().toPath())
                .orElse(null);
    }

    /**
     * The directories to report from: the configured {@code inputDirs} when there are any —
     * subprojects that have not been built are skipped with a warning — otherwise the single
     * directory the usual detection finds.
     */
    private List<Path> resolveInputDirectories(Path configuredInput, Path defaultInput, Path baseDir, Path junitDir) {
        List<Path> configuredDirs = configuredInputDirectories();
        if (configuredDirs.isEmpty()) {
            return List.of(resolveInputDirectory(configuredInput, List.of(defaultInput), baseDir, junitDir));
        }
        InputDirectories inputs = InputDirectories.resolve(configuredDirs, baseDir);
        if (inputs.isEmpty()) {
            throw new GradleException(inputs.formatMissingInputMessage());
        }
        if (!inputs.missing().isEmpty()) {
            getLogger().warn(inputs.formatSkippedInputMessage());
        }
        return inputs.present();
    }

    private static Path resolveInputDirectory(
            Path configuredInput, List<Path> fallbackCandidates, Path baseDir, Path junitDir) {
        InputDirectoryResolver.Result inputResult =
                InputDirectoryResolver.resolve(configuredInput, fallbackCandidates, baseDir, junitDir);
        return Optional.ofNullable(inputResult.path())
                .filter(Files::exists)
                .orElseThrow(() -> new GradleException(inputResult.formatMissingInputMessage()));
    }

    private void logResult(ReportResult result) {
        if (result.filesGenerated() == 0) {
            getLogger().warn(result.message());
        } else {
            getLogger().lifecycle("Generated {} documentation file(s)", result.filesGenerated());
        }
    }

    private static boolean isSamePath(Path left, Path right) {
        return left.toAbsolutePath().normalize().equals(right.toAbsolutePath().normalize());
    }
}
