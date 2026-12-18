package org.tabletest.reporter.cell;

import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Converts each literal block again with Asciidoctor, inside the table cell a report puts it in,
 * and compares the text a reader sees with the lines the cell held. Each row is a value that a
 * careless escape would let Asciidoctor read as something other than text.
 *
 * <p>The comparison undoes the two marks the block writes on purpose: a glyph for whitespace at the
 * end of a line, and a no-break space for a blank line at either end of the block.
 */
class LiteralBlockRoundTripTest {

    private static final Asciidoctor ASCIIDOCTOR = Asciidoctor.Factory.create();

    @TableTest("""
        Scenario                           | Lines
        A pipe, and one already escaped    | ['a | b', 'c \\\\| d', '|===']
        Markup of every kind               | ['*bold* _em_ `code` #mark# ^sup^ ~sub~', '++pass++ +x+ pass:[y] {name} {sp}', '<tag> &amp; (C) -- ... ->', 'link:x[y] <<ref>> footnote:[z] kbd:[k]']
        A callout at the end of a line     | ['foo <1>', 'bar // <2>']
        Preprocessor directives            | ['include::x.adoc[]', 'ifdef::y[]', 'ifndef::y[]', 'ifeval::[1 == 1]', 'endif::[]', '\\\\include::z[]']
        Lines that delimit blocks          | ['....', '.....', '----', '====', '|===', '++++', '////']
        Lines that start a list or a title | ['* item', '. step', '== Heading', '.Title', '[source]', ':attr: value']
        A comment line                     | ['// comment', 'code();', '  // indented', '/// three']
        A comment line beside references   | ['// note', '{sp} {empty} {name} {set:x}', '\\\\{escaped} {counter:n}', 'C:\\\\path\\\\{dir}']
        Indentation and blank lines inside | ['    deep', 'flat', '', '  back']
        Whitespace at the end of a line    | ['spaces  ', 'tab\t', 'both \t']
        Blank lines at both ends           | ['', '', 'middle', '']
        Only blank lines                   | ['', '']
        """)
    void showsTheLinesAsWritten(@Lines List<String> lines) {
        String block = AsciiDocLiteralBlock.of(lines, List.of("lines")).orElseThrow();

        String html = ASCIIDOCTOR.convert(
                "[cols=\"1,1\"]\n|===\na|" + block + "\na|beside\n|===\n",
                Options.builder().safe(SafeMode.SAFE).build());

        assertThat(shownText(Jsoup.parse(html).body())).isEqualTo(String.join("\n", lines));
    }

    /** The text of the block's only pre, with the deliberate marks taken back out. */
    private static String shownText(Element body) {
        assertThat(body.select("td")).hasSize(2);
        String shown = body.select("td").first().select("pre").first().wholeText();
        return shown.replace("\u2423", " ")
                .replace("\u21E5", "\t")
                .lines()
                .map(line -> line.equals("\u00a0") ? "" : line)
                .reduce((first, second) -> first + "\n" + second)
                .orElse("");
    }
}
