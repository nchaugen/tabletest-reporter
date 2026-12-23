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

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.tabletest.reporter.EarlierRuns;
import org.tabletest.reporter.InputDirectories;
import org.tabletest.reporter.ReportConfiguration;
import org.tabletest.reporter.ReportConfigurationResolver;
import org.tabletest.reporter.ReportOptions;
import org.tabletest.reporter.ReportResult;
import org.tabletest.reporter.SiteChromeOptions;
import org.tabletest.reporter.TableTestReporter;

import java.io.File;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/**
 * The report-level options and the report run itself, shared by the plugin's goals: one goal
 * reports a single project, the other aggregates a whole reactor, and they differ only in where the
 * input directories come from.
 */
abstract class AbstractReportMojo extends AbstractMojo {

    @Parameter(property = "tabletest.report.format", defaultValue = "asciidoc")
    protected String format;

    @Parameter(
            property = "tabletest.report.outputDirectory",
            defaultValue = "${project.build.directory}/generated-docs/tabletest")
    protected File outputDirectory;

    @Parameter(property = "tabletest.report.templateDirectory")
    protected File templateDirectory;

    @Parameter(property = "tabletest.report.indexDepth", defaultValue = "infinite")
    protected String indexDepth;

    @Parameter(property = "tabletest.report.configFile", defaultValue = "${project.basedir}/tabletest-reporter.yaml")
    protected File configFile;

    /**
     * The instant to stamp the report with, in ISO-8601. Left unset the report reads the clock, so
     * a build that reruns writes a different page every time. Set it to the build's
     * {@code SOURCE_DATE_EPOCH} for a report that is the same bytes from the same tests.
     */
    @Parameter(property = "tabletest.report.generatedAt")
    protected String generatedAt;

    /**
     * Addresses of the stylesheets of the site that hosts the HTML report, loaded on every page in
     * this order. A relative address resolves against the report root. Replaces
     * {@code site.stylesheets} in the config file.
     */
    @Parameter(property = "tabletest.report.siteStylesheets")
    protected List<String> siteStylesheets;

    /**
     * Addresses of the scripts of the site that hosts the HTML report, loaded at the end of every
     * page in this order. A relative address resolves against the report root. Replaces
     * {@code site.scripts} in the config file.
     */
    @Parameter(property = "tabletest.report.siteScripts")
    protected List<String> siteScripts;

    /**
     * Set to false to leave out the light/dark button of the HTML report, for a site that brings
     * its own. Replaces {@code site.themeToggle} in the config file.
     */
    @Parameter(property = "tabletest.report.themeToggle")
    protected Boolean themeToggle;

    /**
     * A file of plain HTML to insert at the end of the head of every HTML page, after the site's
     * stylesheets. Replaces {@code site.head} in the config file.
     */
    @Parameter(property = "tabletest.report.siteHead")
    protected File siteHead;

    /**
     * A file of plain HTML to insert at the start of the body of every HTML page. Replaces
     * {@code site.header} in the config file.
     */
    @Parameter(property = "tabletest.report.siteHeader")
    protected File siteHeader;

    /**
     * A file of plain HTML to insert at the end of the body of every HTML page, before the site's
     * scripts. Replaces {@code site.footer} in the config file.
     */
    @Parameter(property = "tabletest.report.siteFooter")
    protected File siteFooter;

    /**
     * The TableTest results of a test run from before your work. The HTML report then gets the page
     * <em>What changed</em>, with the new, changed and removed rows since that run.
     */
    @Parameter(property = "tabletest.report.before")
    protected File before;

    /**
     * What to call the run of {@code before}, such as {@code main at 1a2b3c4}. The page <em>What
     * changed</em> then says what it compares with.
     */
    @Parameter(property = "tabletest.report.beforeName")
    protected String beforeName;

    /**
     * The TableTest results of each failed test run of your work, the earliest run first. The page
     * <em>What changed</em> then shows what the old code gave for a new row. Needs {@code before}.
     */
    @Parameter(property = "tabletest.report.failedRuns")
    protected List<File> failedRuns;

    @Parameter(defaultValue = "${project.basedir}", readonly = true)
    protected File baseDirectory;

    /** Generates the report for the given input directories and logs its outcome. */
    protected void generateReport(List<Path> inputDirs, Path outputDir) {
        ReportConfiguration config = ReportConfigurationResolver.resolve(new ReportOptions(
                format,
                toPath(templateDirectory),
                indexDepth,
                null,
                toPath(configFile),
                pinnedInstant(),
                new SiteChromeOptions(
                        siteStylesheets,
                        siteScripts,
                        themeToggle,
                        toPath(siteHead),
                        toPath(siteHeader),
                        toPath(siteFooter)),
                earlierRuns()));
        logResult(new TableTestReporter(config).report(inputDirs, outputDir));
    }

    private EarlierRuns earlierRuns() {
        return new EarlierRuns(
                toPath(before),
                beforeName,
                failedRuns == null
                        ? List.of()
                        : failedRuns.stream().map(File::toPath).toList());
    }

    /** The instant the build pinned, or null to read the clock. A value that is not an instant fails the build. */
    private Instant pinnedInstant() {
        if (generatedAt == null || generatedAt.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(generatedAt.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid generatedAt instant: '" + generatedAt
                    + "'. Expected ISO-8601, for example 2026-07-20T14:32:09Z.");
        }
    }

    /** Reports the directories that are not there, without stopping a report the others can still fill. */
    protected void warnAboutMissing(InputDirectories inputs) {
        if (!inputs.missing().isEmpty()) {
            getLog().warn(inputs.formatSkippedInputMessage());
        }
    }

    protected static Path toPath(File file) {
        return toPath(file, null);
    }

    protected static Path toPath(File file, Path defaultPath) {
        return Optional.ofNullable(file).map(File::toPath).orElse(defaultPath);
    }

    private void logResult(ReportResult result) {
        if (result.filesGenerated() == 0) {
            getLog().warn(result.message());
        } else {
            getLog().info("Generated " + result.filesGenerated() + " documentation file(s)");
        }
    }
}
