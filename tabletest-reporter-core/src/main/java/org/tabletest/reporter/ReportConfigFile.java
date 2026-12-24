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
package org.tabletest.reporter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * The report-level settings a project declares in its {@code tabletest-reporter.yaml} sidecar file.
 * The file is read once per report run and yields every curation model it carries. An absent path,
 * or one that is not a readable regular file, yields {@link #EMPTY} so a project without the file
 * reports exactly as before. Every entry point resolves the file's location the same way — an
 * explicit configuration path, else {@link #DEFAULT_FILE_NAME} in the project directory — and hands
 * the resulting path here through {@link ReportOptions}.
 *
 * @param specMetadata the spec title, intro and feature ordering declared in the file
 * @param publishSelection the pages held back or re-admitted by the file's publish section
 * @param siteLink the link back to the hosting site declared by the file's site section
 * @param frontMatter the front matter written above every AsciiDoc and Markdown page
 * @param siteChrome the stylesheets, scripts and mode button the file's site section declares
 * @param pagePer what the HTML report writes one page for
 */
public record ReportConfigFile(
        SpecMetadata specMetadata,
        PublishSelection publishSelection,
        SiteLink siteLink,
        FrontMatter frontMatter,
        SiteChrome siteChrome,
        PagePer pagePer) {

    /** The conventional sidecar file name, looked for in the project directory by default. */
    public static final String DEFAULT_FILE_NAME = "tabletest-reporter.yaml";

    /** The absent case: the settings a project with no sidecar file reports under. */
    public static final ReportConfigFile EMPTY = new ReportConfigFile(
            SpecMetadata.EMPTY,
            PublishSelection.EMPTY,
            SiteLink.NONE,
            FrontMatter.NONE,
            SiteChrome.NONE,
            PagePer.TABLE);

    private static final ContextLoader LOADER = new ContextLoader();

    /**
     * Reads the settings declared at the given configuration file path.
     *
     * @param configFile the resolved sidecar path, or null when none applies
     * @return the parsed settings, or {@link #EMPTY} when the file is absent
     */
    public static ReportConfigFile read(Path configFile) {
        return read(configFile, SiteChromeOptions.NONE);
    }

    /** Reads the sidecar, applying site options before opening any include files. */
    static ReportConfigFile read(Path configFile, SiteChromeOptions siteOptions) {
        if (configFile == null || !Files.isRegularFile(configFile)) {
            return parse(Map.of(), Path.of(""), siteOptions);
        }
        return parse(LOADER.fromYaml(configFile), configFile.toAbsolutePath().getParent(), siteOptions);
    }

    /**
     * The files the given configuration file has the reporter read, besides itself: the include
     * files its site section names and that exist. A build tool tracks them as inputs, so a change
     * to one of them makes the report out of date.
     *
     * @param configFile the resolved sidecar path, or null when none applies
     * @return the existing files the sidecar names, empty when it names none or is absent
     */
    public static List<Path> filesItNames(Path configFile) {
        if (configFile == null || !Files.isRegularFile(configFile)) {
            return List.of();
        }
        Map<String, Object> yaml = LOADER.fromYaml(configFile);
        if (yaml == null || !(yaml.get("site") instanceof Map<?, ?> site)) {
            return List.of();
        }
        return SiteIncludes.filesNamed(site, configFile.toAbsolutePath().getParent()).stream()
                .filter(Files::isRegularFile)
                .toList();
    }

    /** Parses the settings from a raw YAML map, yielding {@link #EMPTY} for an empty document. */
    static ReportConfigFile parse(Map<String, Object> yaml) {
        return parse(yaml, Path.of(""), SiteChromeOptions.NONE);
    }

    /**
     * Parses the settings from a raw YAML map, reading any file the file's site section names
     * from the given directory.
     */
    private static ReportConfigFile parse(Map<String, Object> yaml, Path baseDirectory, SiteChromeOptions siteOptions) {
        SiteChrome siteChrome = SiteChrome.parse(yaml, baseDirectory, siteOptions);
        if (yaml == null || yaml.isEmpty()) {
            return siteChrome.equals(SiteChrome.NONE)
                    ? EMPTY
                    : new ReportConfigFile(
                            SpecMetadata.EMPTY,
                            PublishSelection.EMPTY,
                            SiteLink.NONE,
                            FrontMatter.NONE,
                            siteChrome,
                            PagePer.TABLE);
        }
        return new ReportConfigFile(
                SpecMetadata.parse(yaml),
                PublishSelection.parse(yaml),
                SiteLink.parse(yaml),
                FrontMatter.parse(yaml),
                siteChrome,
                PagePer.parse(yaml));
    }
}
