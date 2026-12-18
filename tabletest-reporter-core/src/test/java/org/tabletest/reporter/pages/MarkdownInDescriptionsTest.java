package org.tabletest.reporter.pages;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;
import org.tabletest.reporter.support.PublishedReport;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Markdown in a description")
@Description("""
        A description can use a small part of Markdown: paragraphs, lists, code, emphasis, links
        and code blocks. The HTML report renders that part. Any other Markdown shows as plain
        text, so a description written without Markdown in mind reads as it did before.

        The rules below read a report of one test class, com.example.orders.OrderTest, whose only
        table is items. The descriptions come from the tabletest-reporter.yaml sidecar file: its
        intro describes the root index page, and the feature order-test describes the class page.
        A test class or a table takes its description from the test code instead, and the page
        renders it in the same way.

        Each expected value is the HTML of the description, without the class that marks each of
        its blocks as part of a description.
        """)
class MarkdownInDescriptionsTest {

    /** The report every rule below is read off. */
    private static final List<String> PUBLISHED_TABLES = List.of("com.example.orders.OrderTest#items");

    @TempDir
    Path workingDir;

    @DisplayName("Renders the Markdown subset of a description")
    @Description("""
            These are the parts of Markdown a description can use. Each follows CommonMark, the
            common specification of Markdown, so a description reads the same here as in a
            Markdown page. A link goes to a web address, or to an address relative to the page.
            """)
    @TableTest("""
        Scenario                       | Description                                                                    | Rendered?
        Two paragraphs                 | ['First.', '', 'Second.']                                                      | '<p>First.</p><p>Second.</p>'
        A line break inside one        | ['A first line', 'and a second.']                                              | '<p>A first line and a second.</p>'
        A code span                    | 'Reads `Order.total`.'                                                         | '<p>Reads <code>Order.total</code>.</p>'
        Emphasis                       | {'The *Overdue* group', 'The _Overdue_ group'}                                 | '<p>The <em>Overdue</em> group</p>'
        Strong emphasis                | {'**Never** twice', '__Never__ twice'}                                         | '<p><strong>Never</strong> twice</p>'
        A bullet list after a sentence | {['Two kinds:', '- first', '- second'], ['Two kinds:', '* first', '* second']} | '<p>Two kinds:</p><ul><li>first</li><li>second</li></ul>'
        A numbered list                | ['Steps:', '1. read', '2. render']                                             | '<p>Steps:</p><ol><li>read</li><li>render</li></ol>'
        A list inside a list           | ['- outer', '  - inner']                                                       | '<ul><li>outer<ul><li>inner</li></ul></li></ul>'
        An https link                  | 'See [the guide](https://tabletest.org/guide).'                                | '<p>See <a href="https://tabletest.org/guide">the guide</a>.</p>'
        An http link                   | 'See [the guide](http://tabletest.org/guide).'                                 | '<p>See <a href="http://tabletest.org/guide">the guide</a>.</p>'
        A link relative to the page    | 'See [the index](../index.html).'                                              | '<p>See <a href="../index.html">the index</a>.</p>'
        A fenced code block            | ['```', 'int a;', 'int b;', '```']                                             | ['<pre><code>int a;', 'int b;</code></pre>']
        """)
    void rendersTheMarkdownSubset(@Lines String description, @Lines String rendered) {
        assertThat(rootIndexDescription(description)).isEqualTo(rendered);
    }

    @DisplayName("Shows any other Markdown as plain text")
    @Description("""
            A heading would compete with the page's own headings, and HTML in a description would
            change the page around it. So these parts of Markdown show as the text they were typed
            as. A link to any address other than a web address or a relative one shows as text too.
            """)
    @TableTest("""
        Scenario                  | Description                          | Rendered?
        A heading                 | '# Orders'                           | '<p># Orders</p>'
        A block quote             | '> A quote'                          | '<p>&gt; A quote</p>'
        An indented block         | ['Intro:', '', '    indented']       | '<p>Intro:</p><p>indented</p>'
        A thematic break          | ['Above', '', '---', '', 'Below']    | '<p>Above</p><p>---</p><p>Below</p>'
        A table                   | ['| a | b |', '|---|---|']           | '<p>| a | b | |---|---|</p>'
        An image                  | 'A ![chart](chart.png) here'         | '<p>A ![chart](chart.png) here</p>'
        An HTML tag               | 'Reads table.<format>.peb'           | '<p>Reads table.&lt;format&gt;.peb</p>'
        A link to a mail address  | '[Mail us](mailto:team@example.com)' | '<p>[Mail us](mailto:team@example.com)</p>'
        A link that runs a script | '[Run](javascript:alert(1))'         | '<p>[Run](javascript:alert(1))</p>'
        """)
    void showsOtherMarkdownAsPlainText(@Lines String description, String rendered) {
        assertThat(rootIndexDescription(description)).isEqualTo(rendered);
    }

    @DisplayName("Keeps a marker character that marks nothing")
    @Description("""
            An asterisk or an underscore marks emphasis only where it opens and closes a word. A
            backslash before a marker character shows that character as typed.
            """)
    @TableTest("""
        Scenario                        | Description                    | Rendered?
        A file pattern                  | 'Reads *.java and *.kt files.' | '<p>Reads *.java and *.kt files.</p>'
        A name with underscores         | 'Sets my_field and its_twin.'  | '<p>Sets my_field and its_twin.</p>'
        A product                       | 'Gives 2 * 3 * 4.'             | '<p>Gives 2 * 3 * 4.</p>'
        A backslash before a marker     | 'Writes \\*plain\\* text.'     | '<p>Writes *plain* text.</p>'
        A minus sign that starts a line | ['From', '-1 to 1.']           | '<p>From -1 to 1.</p>'
        """)
    void keepsAMarkerThatMarksNothing(@Lines String description, String rendered) {
        assertThat(rootIndexDescription(description)).isEqualTo(rendered);
    }

    @DisplayName("Renders Markdown wherever a page shows a description")
    @Description("""
            The class page shows the description of its feature. A table page shows the same
            description above the rule's own, as the description of the page the rule sits under.
            """)
    @TableTest("""
        Scenario             | Page URL                            | Description | Rendered?
        Each page that shows | {/, /order-test, /order-test/items} | 'A *rule*.' | '<p>A <em>rule</em>.</p>'
        """)
    void rendersMarkdownWhereverAPageShowsADescription(String pageUrl, String description, String rendered) {
        String sidecar = "intro: " + quoted(description) + "\n"
                + "features:\n"
                + "  - name: order-test\n"
                + "    description: " + quoted(description) + "\n";
        Document page = PublishedReport.pageWithSidecarAt(pageUrl, sidecar, PUBLISHED_TABLES, workingDir);

        assertThat(descriptionOf(page)).isEqualTo(rendered);
    }

    private String rootIndexDescription(String description) {
        String sidecar = "intro: " + quoted(description) + "\n";
        return descriptionOf(PublishedReport.pageWithSidecarAt("/", sidecar, PUBLISHED_TABLES, workingDir));
    }

    /** The HTML of every block marked as part of a description, without the mark, in page order. */
    private static String descriptionOf(Document page) {
        page.outputSettings().prettyPrint(false);
        return page.select("main .description").stream()
                .map(Element::clone)
                .map(block -> block.removeAttr("class").outerHtml())
                .map(html -> html.replaceAll("\\n(?=<)|(?<=>)\\n", ""))
                .collect(Collectors.joining());
    }

    /** The text as a YAML double-quoted scalar, so a cell reaches the sidecar file unchanged. */
    private static String quoted(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }
}
