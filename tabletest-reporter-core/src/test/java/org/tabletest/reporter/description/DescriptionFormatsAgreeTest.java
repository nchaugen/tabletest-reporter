package org.tabletest.reporter.description;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders each description again from the text a Markdown or AsciiDoc page carries, and compares
 * what a reader sees with the HTML report. commonmark-java stands in for a Markdown site and
 * Asciidoctor for an AsciiDoc site. Each row is a description that a careless escape would let
 * through as markup.
 */
class DescriptionFormatsAgreeTest {

    private static final Asciidoctor ASCIIDOCTOR = Asciidoctor.Factory.create();
    private static final Parser COMMONMARK = Parser.builder().build();
    private static final HtmlRenderer COMMONMARK_HTML =
            HtmlRenderer.builder().softbreak(" ").build();

    /**
     * Asciidoctor's typographic replacements, written back as the characters they replace. The
     * zero-width space goes first, because Asciidoctor writes one after some of the others.
     */
    private static final List<Map.Entry<String, String>> TYPOGRAPHY = List.of(
            Map.entry("\u200b", ""),
            Map.entry("\u2009\u2014\u2009", " -- "),
            Map.entry("\u2014", "--"),
            Map.entry("\u2026", "..."),
            Map.entry("\u2019", "'"),
            Map.entry("\u2018", "'"),
            Map.entry("\u00a9", "(C)"),
            Map.entry("\u2192", "->"),
            Map.entry("\u21d2", "=>"));

    @TableTest("""
        Scenario                           | Description
        Emphasis inside a word             | 'intra*word*emphasis and snake_case_name'
        Strong around emphasis             | 'Mixed **bold _and em_** text'
        Marks next to punctuation          | '(*a*) [*b*] and *emphasis*, then text'
        Marks next to a letter             | ['**strong**text and `code`text', 'and Wine`s `code`s']
        Code that holds a plus or a tick   | 'Use `a+b` and `` a`b `` and ` spaced `.'
        A link with marked text            | 'See [the *guide*](https://tabletest.org/a b) and [x](../y.html).'
        An admonition label                | 'NOTE: not an admonition'
        A description list term            | 'term:: not a list'
        AsciiDoc block syntax on a line    | ['Line one', '. not a title', '* not a list', '+', '----']
        AsciiDoc inline syntax             | 'a {attr} and [[anchor]] and <<xref>> and #mark# and ^sup^ and ~sub~'
        Addresses AsciiDoc links           | 'mail me@example.com or visit https://example.com'
        Backslashes                        | 'back\\\\slash and C:\\\\path\\\\to'
        A plus at the end of a line        | ['ends with +', 'the next line']
        Pipes and tildes                   | 'pipe | and ~tilde~ and ~~strike~~'
        Typography                         | '--option and a -- dash and ... (C) ->'
        A code block that holds delimiters | ['```', '----', 'code', '----', '```']
        A list item of several blocks      | ['- one', '- two', '', '  second paragraph', '- three', '  ```java', '  int a;', '  ```']
        Lists of both kinds, nested        | ['1. a', '   - b', '     1. c']
        A numbered list from three         | ['3. third', '4. fourth']
        Two lists in a row                 | ['- a', '', '* b']
        """)
    void showsTheSameInEveryFormat(@Lines String description) {
        Element html = body(HtmlDescription.of(description, "description"));

        Element fromMarkdown = body(COMMONMARK_HTML.render(COMMONMARK.parse(MarkdownDescription.of(description))));
        Element fromAsciiDoc = body(ASCIIDOCTOR.convert(
                AsciiDocDescription.of(description),
                Options.builder().safe(SafeMode.SAFE).build()));

        assertThat(seen(fromMarkdown)).isEqualTo(seen(html));
        assertThat(seen(fromAsciiDoc)).isEqualTo(seen(html));
    }

    private static Element body(String html) {
        return Jsoup.parse(html).body();
    }

    /** What a reader sees: the marks on the text, counted by kind, and the text itself. */
    private static String seen(Element body) {
        String marks = Stream.of("em", "strong", "code", "a", "li", "pre", "ul", "ol")
                .map(tag -> tag + "="
                        + body.select(tag).stream()
                                .filter(element -> !(tag.equals("code")
                                        && element.parent().tagName().equals("pre")))
                                .count())
                .collect(Collectors.joining(","));
        return marks + " " + untypeset(body.text()).replaceAll("\\s+", " ").strip();
    }

    private static String untypeset(String text) {
        String plain = text;
        for (Map.Entry<String, String> replacement : TYPOGRAPHY) {
            plain = plain.replace(replacement.getKey(), replacement.getValue());
        }
        return plain;
    }
}
