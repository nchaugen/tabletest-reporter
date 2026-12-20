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
 * A failed row result can have no message: the report format makes {@code errorMessage}
 * optional. A table page then names the broken scenario and shows no empty block for a message.
 */
public class FailureWithNoMessageRenderingTest {

    private final TemplateEngine templateEngine = new TemplateEngine();

    private final Map<String, Object> failedWithNoMessage = new ContextLoader().fromYaml("""
        title: Counts the days
        headers:
          - value: Month
        rows:
          - - value: "February"
              roles:
              - "failed"
        rowResults:
          - rowIndex: !!int "1"
            passed: !!bool "false"
            status: "failed"
            displayName: "Case 1"
        """);

    @Test
    void html_names_the_broken_scenario_and_shows_no_empty_message() {
        String rendered = templateEngine.renderTable(HTML, failedWithNoMessage);

        assertThat(rendered)
                .contains("Broken scenarios")
                .contains("<summary>Case 1</summary>")
                .doesNotContain("<pre>");
    }

    @Test
    void markdown_names_the_broken_scenario_and_shows_no_empty_message() {
        String rendered = templateEngine.renderTable(MARKDOWN, failedWithNoMessage);

        assertThat(rendered).contains("### Failed Rows\n\n**Case 1**").doesNotContain("```");
    }

    @Test
    void asciidoc_names_the_broken_scenario_and_shows_no_empty_message() {
        String rendered = templateEngine.renderTable(ASCIIDOC, failedWithNoMessage);

        assertThat(rendered).contains("=== Failed Rows\n\n*Case 1*").doesNotContain("----");
    }
}
