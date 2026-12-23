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

import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.ProjectLayout;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.ProviderFactory;

import javax.inject.Inject;

/**
 * Gradle extension to configure TableTest Reporter.
 */
public abstract class TableTestReporterExtension {

    private final Property<String> format;
    private final DirectoryProperty inputDir;
    private final ConfigurableFileCollection inputDirs;
    private final DirectoryProperty outputDir;
    private final DirectoryProperty templateDir;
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

    /**
     * Creates a new extension instance with default configuration values.
     *
     * @param objects Gradle object factory for creating properties
     * @param layout project layout for resolving build directory paths
     * @param providers provider factory for creating providers
     */
    @Inject
    public TableTestReporterExtension(ObjectFactory objects, ProjectLayout layout, ProviderFactory providers) {
        this.format = objects.property(String.class).convention("asciidoc");
        this.inputDir = objects.directoryProperty();
        this.inputDirs = objects.fileCollection();
        this.outputDir = objects.directoryProperty()
                .convention(layout.getBuildDirectory().dir("generated-docs/tabletest"));
        this.templateDir = objects.directoryProperty();
        this.indexDepth = objects.property(String.class).convention("infinite");
        this.generatedAt = objects.property(String.class);
        this.configFile =
                objects.fileProperty().convention(layout.getProjectDirectory().file("tabletest-reporter.yaml"));
        this.siteStylesheets = objects.listProperty(String.class);
        this.siteScripts = objects.listProperty(String.class);
        this.themeToggle = objects.property(Boolean.class);
        this.siteHead = objects.fileProperty();
        this.siteHeader = objects.fileProperty();
        this.siteFooter = objects.fileProperty();
        this.before = objects.directoryProperty();
        this.beforeName = objects.property(String.class);
        this.failedRuns = objects.fileCollection();
    }

    /**
     * Returns the output format property.
     *
     * @return property for specifying output format (html, asciidoc or markdown)
     */
    public Property<String> getFormat() {
        return format;
    }

    /**
     * Returns the input directory property.
     *
     * @return property for directory containing TableTest YAML files
     */
    public DirectoryProperty getInputDir() {
        return inputDir;
    }

    /**
     * Returns the input directories to merge into one report — for a multi-project build where
     * several subprojects' TableTest output belongs in a single spec. Overrides {@code inputDir}
     * when set; a directory that does not exist is skipped with a warning.
     *
     * @return file collection of directories containing TableTest YAML files
     */
    public ConfigurableFileCollection getInputDirs() {
        return inputDirs;
    }

    /**
     * Returns the output directory property.
     *
     * @return property for directory where generated documentation will be written
     */
    public DirectoryProperty getOutputDir() {
        return outputDir;
    }

    /**
     * Returns the template directory property.
     *
     * @return property for optional custom template directory
     */
    public DirectoryProperty getTemplateDir() {
        return templateDir;
    }

    /**
     * Returns the index depth property.
     *
     * @return property for specifying how many levels to show in index files (1, 2, ..., or "infinite")
     */
    public Property<String> getIndexDepth() {
        return indexDepth;
    }

    /**
     * Returns the generated-at property.
     *
     * @return property for the ISO-8601 instant to stamp the report with, unset to read the clock
     */
    public Property<String> getGeneratedAt() {
        return generatedAt;
    }

    /**
     * Returns the report configuration file property.
     *
     * @return property for the tabletest-reporter.yaml file holding spec title, intro and feature order
     */
    public RegularFileProperty getConfigFile() {
        return configFile;
    }

    /**
     * Returns the addresses of the stylesheets of the site that hosts the HTML report, loaded on
     * every page in this order. A relative address resolves against the report root. Replaces
     * {@code site.stylesheets} in the config file when it holds anything.
     *
     * @return property for the site's stylesheet addresses
     */
    public ListProperty<String> getSiteStylesheets() {
        return siteStylesheets;
    }

    /**
     * Returns the addresses of the scripts of the site that hosts the HTML report, loaded at the
     * end of every page in this order. A relative address resolves against the report root.
     * Replaces {@code site.scripts} in the config file when it holds anything.
     *
     * @return property for the site's script addresses
     */
    public ListProperty<String> getSiteScripts() {
        return siteScripts;
    }

    /**
     * Returns whether the HTML report keeps its light/dark button. Set it to false for a site that
     * brings its own. Replaces {@code site.themeToggle} in the config file when set.
     *
     * @return property for keeping the report's mode button, unset to follow the config file
     */
    public Property<Boolean> getThemeToggle() {
        return themeToggle;
    }

    /**
     * Returns the file of plain HTML to insert at the end of the head of every HTML page. Replaces {@code site.head} in the
     * config file when set.
     *
     * @return property for the file, unset to follow the config file
     */
    public RegularFileProperty getSiteHead() {
        return siteHead;
    }

    /**
     * Returns the file of plain HTML to insert at the start of the body of every HTML page. Replaces {@code site.header} in the
     * config file when set.
     *
     * @return property for the file, unset to follow the config file
     */
    public RegularFileProperty getSiteHeader() {
        return siteHeader;
    }

    /**
     * Returns the file of plain HTML to insert at the end of the body of every HTML page. Replaces {@code site.footer} in the
     * config file when set.
     *
     * @return property for the file, unset to follow the config file
     */
    public RegularFileProperty getSiteFooter() {
        return siteFooter;
    }

    /**
     * Returns the directory with the results of a test run from before the work. The HTML report
     * then gets the page <em>What changed</em>.
     *
     * @return property for the directory, unset to compare nothing
     */
    public DirectoryProperty getBefore() {
        return before;
    }

    /**
     * Returns what to call the run of {@link #getBefore()}, such as {@code main at 1a2b3c4}. The page
     * <em>What changed</em> then says what it compares with.
     *
     * @return property for the name, unset to show no name
     */
    public Property<String> getBeforeName() {
        return beforeName;
    }

    /**
     * Returns the directories with the results of each failed test run of the work, the earliest
     * run first. They tell what the old code gave for a new row.
     *
     * @return file collection of the directories, empty when no failed run was kept
     */
    public ConfigurableFileCollection getFailedRuns() {
        return failedRuns;
    }
}
