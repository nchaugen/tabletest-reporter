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
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Markdown in a description")
@Description("""
        A description can use a small part of Markdown: paragraphs, lists, code, emphasis, links
        and code blocks. Each format renders that part in its own way. Any other Markdown shows as
        plain text, so a description written without Markdown in mind reads as it did before.

        The rules below read a report of one test class, com.example.orders.OrderTest, whose only
        table is items. The descriptions come from the tabletest-reporter.yaml sidecar file: its
        intro describes the root index page, and the feature order-test describes the class page.
        A test class or a table takes its description from the test code instead, and the page
        renders it in the same way.

        The HTML column holds the HTML of the description, without the class that marks each of its
        blocks as part of a description. The Markdown and AsciiDoc columns hold the text the page
        carries, for the reader's own renderer. Where that text must keep a character from becoming
        markup, it escapes the character in the way of its format.
        """)
class MarkdownInDescriptionsTest {

    /** The report every rule below is read off. */
    private static final List<String> PUBLISHED_TABLES = List.of("com.example.orders.OrderTest#items");

    @TempDir
    Path workingDir;

    @DisplayName("Renders the Markdown subset of a description")
    @Description("""
            These are the parts of Markdown a description can use. Each follows CommonMark, the
            common specification of Markdown. A link goes to a web address, or to an address
            relative to the page.
            """)
    @TableTest("""
        Scenario                     | Description                                     | HTML?                                                             | Markdown?                                       | AsciiDoc?
        Two paragraphs               | ['First.', '', 'Second.']                       | '<p>First.</p><p>Second.</p>'                                     | ['First.', '', 'Second.']                       | ['First.', '', 'Second.']
        A line break inside one      | ['A first line', 'and a second.']               | '<p>A first line and a second.</p>'                               | ['A first line', 'and a second.']               | ['A first line', 'and a second.']
        A code span                  | 'Reads `Order.total`.'                          | '<p>Reads <code>Order.total</code>.</p>'                          | 'Reads `Order.total`.'                          | 'Reads `+Order.total+`.'
        Emphasis between asterisks   | 'The *Overdue* group'                           | '<p>The <em>Overdue</em> group</p>'                               | 'The *Overdue* group'                           | 'The _Overdue_ group'
        Emphasis between underscores | 'The _Overdue_ group'                           | '<p>The <em>Overdue</em> group</p>'                               | 'The _Overdue_ group'                           | 'The _Overdue_ group'
        Strong emphasis              | {'**Never** twice', '__Never__ twice'}          | '<p><strong>Never</strong> twice</p>'                             | '**Never** twice'                               | '*Never* twice'
        A dash list after a sentence | ['Two kinds:', '- first', '- second']           | '<p>Two kinds:</p><ul><li>first</li><li>second</li></ul>'         | ['Two kinds:', '', '- first', '- second']       | ['Two kinds:', '', '* first', '* second']
        A star list after a sentence | ['Two kinds:', '* first', '* second']           | '<p>Two kinds:</p><ul><li>first</li><li>second</li></ul>'         | ['Two kinds:', '', '* first', '* second']       | ['Two kinds:', '', '* first', '* second']
        A numbered list              | ['Steps:', '1. read', '2. render']              | '<p>Steps:</p><ol><li>read</li><li>render</li></ol>'              | ['Steps:', '', '1. read', '2. render']          | ['Steps:', '', '. read', '. render']
        A list inside a list         | ['- outer', '  - inner']                        | '<ul><li>outer<ul><li>inner</li></ul></li></ul>'                  | ['- outer', '  - inner']                        | ['* outer', '** inner']
        An https link                | 'See [the guide](https://tabletest.org/guide).' | '<p>See <a href="https://tabletest.org/guide">the guide</a>.</p>' | 'See [the guide](https://tabletest.org/guide).' | 'See link:https://tabletest.org/guide[the guide].'
        An http link                 | 'See [the guide](http://tabletest.org/guide).'  | '<p>See <a href="http://tabletest.org/guide">the guide</a>.</p>'  | 'See [the guide](http://tabletest.org/guide).'  | 'See link:http://tabletest.org/guide[the guide].'
        A link relative to the page  | 'See [the index](../index.html).'               | '<p>See <a href="../index.html">the index</a>.</p>'               | 'See [the index](../index.html).'               | 'See link:../index.html[the index].'
        A fenced code block          | ['```', 'int a;', 'int b;', '```']              | ['<pre><code>int a;', 'int b;</code></pre>']                      | ['```', 'int a;', 'int b;', '```']              | ['----', 'int a;', 'int b;', '----']
        """)
    void rendersTheMarkdownSubset(
            @Lines String description, @Lines String html, @Lines String markdown, @Lines String asciidoc) {
        assertThat(rootIndexDescription(description)).isEqualTo(html);
        assertThat(rootIndexDescription(description, "markdown")).isEqualTo(markdown);
        assertThat(rootIndexDescription(description, "asciidoc")).isEqualTo(asciidoc);
    }

    @DisplayName("Shows any other Markdown as plain text")
    @Description("""
            A heading would compete with the page's own headings, and HTML in a description would
            change the page around it. So these parts of Markdown show as the text they were typed
            as. A link to any address other than a web address or a relative one shows as text too.

            The Markdown page writes a character that some Markdown renderers read as markup, and
            others do not, as a character reference: the angle brackets, the pipe and the tilde.
            """)
    @TableTest("""
        Scenario                  | Description                          | HTML?                                       | Markdown?                                                | AsciiDoc?
        A heading                 | '# Orders'                           | '<p># Orders</p>'                           | '\\# Orders'                                             | '+#+ Orders'
        A block quote             | '> A quote'                          | '<p>&gt; A quote</p>'                       | '&gt; A quote'                                           | '+>+ A quote'
        An indented block         | ['Intro:', '', '    indented']       | '<p>Intro:</p><p>indented</p>'              | ['Intro:', '', 'indented']                               | ['Intro:', '', 'indented']
        A thematic break          | ['Above', '', '---', '', 'Below']    | '<p>Above</p><p>---</p><p>Below</p>'        | ['Above', '', '\\---', '', 'Below']                      | ['Above', '', '+---+', '', 'Below']
        A table                   | ['| a | b |', '|---|---|']           | '<p>| a | b | |---|---|</p>'                | ['&#124; a &#124; b &#124;', '&#124;---&#124;---&#124;'] | ['+|+ a | b |', '+|---|---|+']
        An image                  | 'A ![chart](chart.png) here'         | '<p>A ![chart](chart.png) here</p>'         | 'A !\\[chart\\](chart.png) here'                         | 'A +![chart](chart.png)+ here'
        An HTML tag               | 'Reads table.<format>.peb'           | '<p>Reads table.&lt;format&gt;.peb</p>'     | 'Reads table.&lt;format&gt;.peb'                         | 'Reads table.<format>.peb'
        A link to a mail address  | '[Mail us](mailto:team@example.com)' | '<p>[Mail us](mailto:team@example.com)</p>' | '\\[Mail us\\](mailto:team@example.com)'                 | '+[Mail+ +us](mailto:team@example.com)+'
        A link that runs a script | '[Run](javascript:alert(1))'         | '<p>[Run](javascript:alert(1))</p>'         | '\\[Run\\](javascript:alert(1))'                         | '+[Run](javascript:alert(1))+'
        """)
    void showsOtherMarkdownAsPlainText(
            @Lines String description, String html, @Lines String markdown, @Lines String asciidoc) {
        assertThat(rootIndexDescription(description)).isEqualTo(html);
        assertThat(rootIndexDescription(description, "markdown")).isEqualTo(markdown);
        assertThat(rootIndexDescription(description, "asciidoc")).isEqualTo(asciidoc);
    }

    @DisplayName("Keeps a marker character that marks nothing")
    @Description("""
            An asterisk or an underscore marks emphasis only where it opens and closes a word. A
            backslash before a marker character shows that character as typed.
            """)
    @TableTest("""
        Scenario                        | Description                    | HTML?                                 | Markdown?                          | AsciiDoc?
        A file pattern                  | 'Reads *.java and *.kt files.' | '<p>Reads *.java and *.kt files.</p>' | 'Reads \\*.java and \\*.kt files.' | 'Reads +*.java+ and +*.kt+ files.'
        A name with underscores         | 'Sets my_field and its_twin.'  | '<p>Sets my_field and its_twin.</p>'  | 'Sets my\\_field and its\\_twin.'  | 'Sets +my_field+ and +its_twin.+'
        A product                       | 'Gives 2 * 3 * 4.'             | '<p>Gives 2 * 3 * 4.</p>'             | 'Gives 2 \\* 3 \\* 4.'             | 'Gives 2 +*+ 3 +*+ 4.'
        A backslash before a marker     | 'Writes \\*plain\\* text.'     | '<p>Writes *plain* text.</p>'         | 'Writes \\*plain\\* text.'         | 'Writes +*plain*+ text.'
        A minus sign that starts a line | ['From', '-1 to 1.']           | '<p>From -1 to 1.</p>'                | ['From', '\\-1 to 1.']             | ['From', '+-1+ to 1.']
        """)
    void keepsAMarkerThatMarksNothing(
            @Lines String description, String html, @Lines String markdown, @Lines String asciidoc) {
        assertThat(rootIndexDescription(description)).isEqualTo(html);
        assertThat(rootIndexDescription(description, "markdown")).isEqualTo(markdown);
        assertThat(rootIndexDescription(description, "asciidoc")).isEqualTo(asciidoc);
    }

    @DisplayName("Renders Markdown wherever a page shows a description")
    @Description("""
            The class page shows the description of its feature. A table page shows the same
            description above the rule's own, as the description of the page the rule sits under.
            A Markdown or AsciiDoc page holds the rendered text as one of its lines.
            """)
    @TableTest("""
        Scenario       | Format   | Page URL                            | Description              | Shown As?
        HTML pages     | html     | {/, /order-test, /order-test/items} | 'A *rule* for my_field.' | '<p>A <em>rule</em> for my_field.</p>'
        Markdown pages | markdown | {/, /order-test, /order-test/items} | 'A *rule* for my_field.' | 'A *rule* for my\\_field.'
        AsciiDoc pages | asciidoc | {/, /order-test, /order-test/items} | 'A *rule* for my_field.' | 'A _rule_ for +my_field.+'
        """)
    void rendersMarkdownWhereverAPageShowsADescription(
            String format, String pageUrl, String description, String shownAs) {
        String sidecar = "intro: " + quoted(description) + "\n"
                + "features:\n"
                + "  - name: order-test\n"
                + "    description: " + quoted(description) + "\n";
        if (format.equals("html")) {
            Document page = PublishedReport.pageWithSidecarAt(pageUrl, sidecar, PUBLISHED_TABLES, workingDir);
            assertThat(descriptionOf(page)).isEqualTo(shownAs);
        } else {
            assertThat(PublishedReport.linesAt(pageUrl, format, sidecar, PUBLISHED_TABLES, workingDir))
                    .contains(shownAs);
        }
    }

    private String rootIndexDescription(String description) {
        String sidecar = "intro: " + quoted(description) + "\n";
        return descriptionOf(PublishedReport.pageWithSidecarAt("/", sidecar, PUBLISHED_TABLES, workingDir));
    }

    /**
     * The description on the root index page of a text format: the lines between the page title
     * and the list of the pages beneath it, without the blank lines around them.
     */
    private String rootIndexDescription(String description, String format) {
        String sidecar = "intro: " + quoted(description) + "\n";
        List<String> lines = PublishedReport.linesAt("/", format, sidecar, PUBLISHED_TABLES, workingDir);
        int title = indexOf(lines, 0, line -> line.startsWith("# ") || line.startsWith("= "));
        int contents = indexOf(lines, title, line -> line.contains("order-test/index."));
        List<String> between = lines.subList(title + 1, contents);
        int first = indexOf(between, 0, line -> !line.isBlank());
        int last = between.size() - 1 - indexOf(between.reversed(), 0, line -> !line.isBlank());
        return String.join("\n", between.subList(first, last + 1));
    }

    private static int indexOf(List<String> lines, int from, Predicate<String> condition) {
        return IntStream.range(from, lines.size())
                .filter(index -> condition.test(lines.get(index)))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The page has no such line: " + lines));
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
