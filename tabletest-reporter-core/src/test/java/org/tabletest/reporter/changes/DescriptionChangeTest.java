package org.tabletest.reporter.changes;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Changed descriptions")
class DescriptionChangeTest {

    @DisplayName("Marks the words that a description lost and gained")
    @Description("""
        A blank cell under *Marked* means that the page shows no change. A word that is gone stands
        between ~ and ~, and a new word between + and +.
        """)
    @TableTest("""
        Scenario                 | Description Before                          | Description Now                    | Marked?
        Nothing edited           | [A trip has one fare.]                      | [A trip has one fare.]             |
        Word replaced            | [A trip has one fare.]                      | [A trip has two fares.]            | 'A trip has ~one fare.~ +two fares.+'
        Words taken out          | ['The app starts, or a backup is restored'] | [A backup is restored]             | '~The app starts, or a~ +A+ backup is restored'
        Words added at the end   | [A trip has one fare.]                      | [A trip has one fare. A day ends.] | 'A trip has one fare. +A day ends.+'
        Description added        |                                             | [A trip has one fare.]             | '+A trip has one fare.+'
        Description taken out    | [A trip has one fare.]                      |                                    | '~A trip has one fare.~'
        Line broken elsewhere    | [A trip has, one fare.]                     | [A trip, has one fare.]            |
        Only the emphasis edited | [A trip has *one* fare.]                    | [A trip has one fare.]             |
        """)
    void marksTheWordsThatChanged(
            @Lines List<String> descriptionBefore, @Lines List<String> descriptionNow, String marked) {
        assertThat(DescriptionChange.between(textOf(descriptionBefore), textOf(descriptionNow))
                        .map(DescriptionChangeTest::marksIn)
                        .orElse(null))
                .isEqualTo(marked);
    }

    @Test
    void keeps_the_blocks_and_the_markup_of_the_description_now() {
        String before = "A trip has:\n\n- one fare\n- a `zone`\n\nNight trips cost more.";
        String now = "A trip has:\n\n- one fare\n- an `area` & a <zone>";

        Element marked = Jsoup.parseBodyFragment(
                        DescriptionChange.between(before, now).orElseThrow())
                .body();

        assertThat(marked.select("ul > li").eachText()).containsExactly("one fare", "an area & a zone <zone>");
        assertThat(marked.select("li code").text()).isEqualTo("area");
        assertThat(marked.select("del").last().text()).isEqualTo("Night trips cost more.");
        assertThat(marked.select("li del, li ins")).isNotEmpty();
    }

    @Test
    void puts_the_space_after_a_lost_word_before_the_markup() {
        assertThat(DescriptionChange.between("Reads the `zone` first.", "Reads the `area` first."))
                .hasValue("<p class=\"description\">Reads the <del>zone</del> <code><ins>area</ins></code> first.</p>");
    }

    /** The lines of a description, as the text that a run records. */
    private static String textOf(List<String> lines) {
        return lines == null ? null : String.join("\n", lines);
    }

    private static String marksIn(String html) {
        Element body = Jsoup.parseBodyFragment(html).body();
        body.select("del").forEach(old -> old.prepend("~").append("~"));
        body.select("ins").forEach(added -> added.prepend("+").append("+"));
        return body.text();
    }
}
