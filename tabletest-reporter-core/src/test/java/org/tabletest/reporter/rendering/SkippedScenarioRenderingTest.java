package org.tabletest.reporter.rendering;

import org.junit.jupiter.api.Test;
import org.tabletest.reporter.ContextLoader;
import org.tabletest.reporter.TemplateEngine;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tabletest.reporter.BuiltInFormat.ASCIIDOC;
import static org.tabletest.reporter.BuiltInFormat.HTML;
import static org.tabletest.reporter.BuiltInFormat.MARKDOWN;

/**
 * A table page states a skipped scenario apart from a broken scenario. The table of these tests
 * has one passed scenario and one skipped scenario, as a writer of the report format states them.
 */
public class SkippedScenarioRenderingTest {

    private final TemplateEngine templateEngine = new TemplateEngine();

    private final Map<String, Object> oneSkipped = new ContextLoader().fromYaml("""
        title: Backup media
        headers:
          - value: Medium
          - value: Supported
        rows:
          - - value: "disk"
              roles:
              - "passed"
            - value: "true"
              roles:
              - "passed"
          - - value: "tape"
              roles:
              - "skipped"
            - value: "false"
              roles:
              - "skipped"
        rowResults:
          - rowIndex: !!int "1"
            passed: !!bool "true"
            status: "passed"
            displayName: "[1] disk, true"
          - rowIndex: !!int "2"
            passed: !!bool "false"
            status: "skipped"
            displayName: "[2] tape, false"
            errorMessage: "No support for <tape>"
        """);

    @Test
    void html_counts_a_skipped_scenario_apart_from_a_broken_one() {
        String rendered = templateEngine.renderTable(HTML, oneSkipped);

        assertThat(rendered)
                .contains("<p class=\"verdict skip\"><span class=\"count\">1</span> of 2 scenarios skipped</p>")
                .doesNotContain("class=\"verdict fail\"")
                .doesNotContain("class=\"verdict pass\"");
    }

    @Test
    void html_marks_the_row_of_a_skipped_scenario() {
        String rendered = templateEngine.renderTable(HTML, oneSkipped);

        assertThat(rendered)
                .contains("<tr class=\"skipped-row\" data-failed=\"false\">")
                .contains("<td class=\"cell skipped\">")
                .contains("skipped scenario</span>")
                .doesNotContain("id=\"failing-only\"");
    }

    @Test
    void html_lists_a_skipped_scenario_with_the_reason_for_the_skip() {
        String rendered = templateEngine.renderTable(HTML, oneSkipped);

        assertThat(rendered)
                .contains("<section class=\"failures skips\">")
                .contains("<h2>Skipped scenarios</h2>")
                .contains("<summary>[2] tape, false</summary>")
                .contains("<pre>No support for &lt;tape&gt;</pre>")
                .doesNotContain("Broken scenarios");
    }

    @Test
    void markdown_lists_a_skipped_scenario_with_the_reason_for_the_skip() {
        String rendered = templateEngine.renderTable(MARKDOWN, oneSkipped);

        assertThat(rendered)
                .contains("### Skipped Rows\n\n**[2] tape, false**\n\n```\nNo support for <tape>\n")
                .doesNotContain("Failed Rows");
    }

    @Test
    void asciidoc_lists_a_skipped_scenario_with_the_reason_for_the_skip() {
        String rendered = templateEngine.renderTable(ASCIIDOC, oneSkipped);

        assertThat(rendered)
                .contains("=== Skipped Rows\n\n*[2] tape, false*\n\n----\nNo support for <tape>\n")
                .doesNotContain("Failed Rows");
    }

    private final Map<String, Object> disabled = new ContextLoader().fromYaml("""
        title: Backup media
        headers:
          - value: Medium
        rows:
          - - value: "disk"
              roles:
              - "skipped"
          - - value: "tape"
              roles:
              - "skipped"
        rowResults:
          - rowIndex: !!int "1"
            passed: !!bool "false"
            status: "skipped"
            displayName: "[1]"
            errorMessage: "Waits for <tape>"
          - rowIndex: !!int "2"
            passed: !!bool "false"
            status: "skipped"
            displayName: "[2]"
            errorMessage: "Waits for <tape>"
        """);

    @Test
    void html_states_once_the_reason_that_every_scenario_was_skipped_for() {
        String rendered = templateEngine.renderTable(HTML, disabled);

        assertThat(rendered)
                .contains("<span class=\"count\">2</span> of 2 scenarios skipped</p>")
                .contains("<summary>Every scenario</summary>")
                .containsOnlyOnce("<pre>Waits for &lt;tape&gt;</pre>")
                .doesNotContain("<summary>[1]</summary>");
    }

    @Test
    void markdown_states_once_the_reason_that_every_scenario_was_skipped_for() {
        String rendered = templateEngine.renderTable(MARKDOWN, disabled);

        assertThat(rendered)
                .contains("### Skipped Rows\n\n**Every scenario**\n\n```\nWaits for <tape>\n")
                .containsOnlyOnce("Waits for <tape>");
    }

    @Test
    void asciidoc_states_once_the_reason_that_every_scenario_was_skipped_for() {
        String rendered = templateEngine.renderTable(ASCIIDOC, disabled);

        assertThat(rendered)
                .contains("=== Skipped Rows\n\n*Every scenario*\n\n----\nWaits for <tape>\n")
                .containsOnlyOnce("Waits for <tape>");
    }
}
