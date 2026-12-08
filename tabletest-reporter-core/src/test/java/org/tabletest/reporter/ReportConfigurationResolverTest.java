package org.tabletest.reporter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.TableTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Unpublished: internal mechanism (report-option resolution), not a user-facing rule.
class ReportConfigurationResolverTest {

    @TempDir
    Path tempDir;

    @TableTest("""
        Scenario               | Format   | Index depth | Single file | Resolved format? | Resolved depth? | Resolved single file?
        Defaults when unset    |          |             |             | asciidoc         | 2147483647      | false
        Markdown alias         | md       | 2           |             | markdown         | 2               | false
        Html with single-file  | html     | 1           | true        | html             | 1               | true
        Infinite depth keyword | markdown | infinite    | false       | markdown         | 2147483647      | false
        """)
    void resolvesFormatIndexDepthAndSingleFile(
            String format,
            String indexDepth,
            Boolean singleFile,
            String resolvedFormat,
            int resolvedDepth,
            boolean resolvedSingleFile) {
        ReportConfiguration config =
                ReportConfigurationResolver.resolve(new ReportOptions(format, null, indexDepth, singleFile, null));

        assertThat(config.format().formatName()).isEqualTo(resolvedFormat);
        assertThat(config.indexDepth().value()).isEqualTo(resolvedDepth);
        assertThat(config.singleFile()).isEqualTo(resolvedSingleFile);
    }

    @TableTest("""
        Scenario                      | Sidecar                                               | Option Stylesheets | Option Scripts | Option Theme Toggle | Stylesheets? | Scripts?    | Theme Toggle?
        No site options               | 'site: {stylesheets: [file.css], scripts: [file.js]}' | []                 | []             |                     | [file.css]   | [file.js]   | true
        Site options set              | 'site: {stylesheets: [file.css], scripts: [file.js]}' | [option.css]       | [option.js]    | false               | [option.css] | [option.js] | false
        One option, no site section   | 'title: Spec'                                         | [option.css]       | []             |                     | [option.css] | []          | true
        Sidecar leaves out the button | 'site: {themeToggle: false}'                          | []                 | []             | true                | []           | []          | true
        """)
    void letsASiteOptionWinOverTheSidecar(
            String sidecar,
            List<String> optionStylesheets,
            List<String> optionScripts,
            Boolean optionThemeToggle,
            List<String> stylesheets,
            List<String> scripts,
            boolean themeToggle)
            throws IOException {
        Path configFile = Files.writeString(tempDir.resolve("tabletest-reporter.yaml"), sidecar);
        SiteChromeOptions options = new SiteChromeOptions(optionStylesheets, optionScripts, optionThemeToggle);

        ReportConfiguration config = ReportConfigurationResolver.resolve(
                new ReportOptions(null, null, null, null, configFile, null, options));

        assertThat(config.siteChrome()).isEqualTo(new SiteChrome(stylesheets, scripts, themeToggle));
    }

    @TableTest("""
        Scenario                | Sidecar Header | Option Header | Header?
        No option               | sidecar.html   |               | <nav>sidecar</nav>
        Both files exist        | sidecar.html   | option.html   | <nav>option</nav>
        No sidecar              |                | option.html   | <nav>option</nav>
        Missing option file     | sidecar.html   | missing.html  |
        Unreadable sidecar file | invalid.html   | option.html   | <nav>option</nav>
        """)
    void letsAnIncludeOptionWinOverTheSidecar(String sidecarHeader, String optionHeader, String header)
            throws IOException {
        Files.writeString(tempDir.resolve("sidecar.html"), "<nav>sidecar</nav>");
        Files.writeString(tempDir.resolve("option.html"), "<nav>option</nav>");
        Files.write(tempDir.resolve("invalid.html"), new byte[] {(byte) 0xFF});
        Path configFile = configWithHeader(sidecarHeader);
        SiteChromeOptions options = new SiteChromeOptions(null, null, null, null, includePath(optionHeader), null);

        ReportConfiguration config = ReportConfigurationResolver.resolve(
                new ReportOptions(null, null, null, null, configFile, null, options));

        assertThat(config.siteChrome().includes().header()).isEqualTo(header);
    }

    private Path configWithHeader(String header) throws IOException {
        Path configFile = tempDir.resolve("tabletest-reporter.yaml");
        if (header != null) {
            Files.writeString(configFile, "site: {header: " + header + "}");
        }
        return configFile;
    }

    private Path includePath(String name) {
        return name == null ? null : tempDir.resolve(name);
    }

    @Test
    void passesValidTemplateDirectoryThrough() {
        ReportConfiguration config =
                ReportConfigurationResolver.resolve(new ReportOptions("asciidoc", tempDir, null, null, null));

        assertThat(config.templateDirectory()).isEqualTo(tempDir);
    }

    @Test
    void resolvesEmptyCurationWhenNoConfigFile() {
        ReportConfiguration config =
                ReportConfigurationResolver.resolve(new ReportOptions(null, null, null, null, null));

        assertThat(config.specMetadata()).isEqualTo(SpecMetadata.EMPTY);
        assertThat(config.publishSelection()).isEqualTo(PublishSelection.EMPTY);
    }

    @Test
    void readsSpecMetadataAndPublishSelectionFromConfiguredFile() throws IOException {
        Path configFile = Files.writeString(tempDir.resolve("tabletest-reporter.yaml"), """
                title: "Core Spec"
                publish:
                  exclude: [parsing]
                """);

        ReportConfiguration config =
                ReportConfigurationResolver.resolve(new ReportOptions(null, null, null, null, configFile));

        assertThat(config.specMetadata().title()).isEqualTo("Core Spec");
        assertThat(config.publishSelection().exclude()).containsExactly("parsing");
    }

    @Test
    void rejectsMissingTemplateDirectory() {
        Path missing = tempDir.resolve("does-not-exist");

        assertThatThrownBy(
                        () -> ReportConfigurationResolver.resolve(new ReportOptions(null, missing, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Template directory does not exist:");
    }

    @Test
    void rejectsTemplatePathThatIsAFile() throws IOException {
        Path file = Files.createFile(tempDir.resolve("template.txt"));

        assertThatThrownBy(() -> ReportConfigurationResolver.resolve(new ReportOptions(null, file, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Template path is not a directory:");
    }
}
