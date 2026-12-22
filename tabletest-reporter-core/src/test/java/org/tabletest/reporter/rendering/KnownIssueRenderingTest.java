package org.tabletest.reporter.rendering;

import org.junit.jupiter.api.Test;
import org.tabletest.reporter.ContextLoader;
import org.tabletest.reporter.TemplateEngine;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tabletest.reporter.BuiltInFormat.ASCIIDOC;
import static org.tabletest.reporter.BuiltInFormat.HTML;
import static org.tabletest.reporter.BuiltInFormat.MARKDOWN;

/**
 * Conformance of each format to the status {@code known-issue}: a scenario that failed as its
 * test said it would. JUnit has no such status, so no run of this project can publish one, and
 * the document is written by hand.
 */
public class KnownIssueRenderingTest {

    private final TemplateEngine templateEngine = new TemplateEngine();

    private final Map<String, Object> oneKnownIssue = new ContextLoader().fromYaml("""
        title: Rounds to the nearest ten
        headers:
          - value: Value
          - value: Rounded
        rows:
          - - value: "12"
              roles:
              - "passed"
            - value: "10"
              roles:
              - "passed"
          - - value: "15"
              roles:
              - "known-issue"
            - value: "20"
              roles:
              - "known-issue"
        rowResults:
          - rowIndex: !!int "1"
            passed: !!bool "true"
            status: "passed"
            displayName: "12, 10"
          - rowIndex: !!int "2"
            passed: !!bool "false"
            status: "known-issue"
            displayName: "15, 20"
            errorMessage: "A <five> rounds down"
        """);

    @Test
    void html_counts_a_known_issue_apart_from_a_broken_scenario() {
        assertThat(templateEngine.renderTable(HTML, oneKnownIssue))
                .contains(
                        "<p class=\"verdict known\"><span class=\"count\">1</span> of 2 scenarios with a known issue</p>")
                .doesNotContain("class=\"verdict fail\"")
                .doesNotContain("class=\"verdict pass\"");
    }

    @Test
    void html_marks_the_row_of_a_known_issue() {
        assertThat(templateEngine.renderTable(HTML, oneKnownIssue))
                .contains("<tr class=\"known-issue-row\" data-failed=\"false\">")
                .contains("<td class=\"cell known-issue\">")
                .contains("known issue</span>")
                .doesNotContain("id=\"failing-only\"");
    }

    @Test
    void html_lists_a_known_issue_with_the_comment_of_the_test() {
        assertThat(templateEngine.renderTable(HTML, oneKnownIssue))
                .contains("<section class=\"failures known\">")
                .contains("<h2>Known issues</h2>")
                .contains("<summary>15, 20</summary>")
                .contains("<pre>A &lt;five&gt; rounds down</pre>")
                .doesNotContain("Broken scenarios");
    }

    @Test
    void html_index_states_every_count_worst_first() {
        Map<String, Object> context = new HashMap<>(Map.of(
                "title",
                "Rounding",
                "status",
                Map.of("total", 9, "passed", 2, "broken", 1, "knownIssues", 2, "skipped", 4)));

        assertThat(templateEngine.renderIndex(HTML, context))
                .contains("<span class=\"count\">1</span> of 9 scenarios broken, 2 with a known issue, 4 skipped</p>");
    }

    @Test
    void markdown_lists_a_known_issue_with_the_comment_of_the_test() {
        assertThat(templateEngine.renderTable(MARKDOWN, oneKnownIssue))
                .contains("### Known Issues\n\n**15, 20**\n\n```\nA <five> rounds down\n")
                .doesNotContain("Failed Rows");
    }

    @Test
    void asciidoc_lists_a_known_issue_with_the_comment_of_the_test() {
        assertThat(templateEngine.renderTable(ASCIIDOC, oneKnownIssue))
                .contains("=== Known Issues\n\n*15, 20*\n\n----\nA <five> rounds down\n")
                .doesNotContain("Failed Rows");
    }
}
