package org.tabletest.reporter.pages;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.BuiltInFormat;
import org.tabletest.reporter.TemplateEngine;
import org.tabletest.reporter.junit.TableTestPublisher;
import org.tabletest.reporter.support.PublishedReport;
import org.tabletest.reporter.support.SampleRun;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The verdict an HTML page states, read off a report of a run that really passed and failed.
 * A verdict comes from rows that ran, so the fixture is a run rather than a page of data.
 */
@DisplayName("Pass/fail rollup")
@Description("""
        Every HTML page states how many of its scenarios pass. A reader arriving at a spec can
        then see whether the code still does what the page says. A table page counts its own
        rows. An index page adds up the pages below it.

        The rules below read a report of a run of three test classes, each with one table of two
        rows. Both rows of sums in AdditionSample pass. One row of differences in
        SubtractionSample claims the wrong answer. An assumption in DivisionSample skips one row
        of quotients. The report root is the index above the three class pages.
        """)
class PassFailRollupTest {

    @TempDir
    Path workingDir;

    @DisplayName("States on an HTML page how many of its scenarios pass")
    @Description("""
            A page with a broken scenario states the count of what is broken first, because a
            reader needs that count first. A skipped scenario did not run. It does not hold, and it
            is not broken, so the page states it in a count of its own. A page where every scenario
            passes says so in one line.

            An index page counts no scenario twice, and counts no scenario that is not below it.
            The root's numbers are therefore the three class pages added together.
            """)
    @TableTest("""
        Scenario                       | Page URL                        | Verdict?
        A table where every row passes | /addition-sample/sums           | All 2 scenarios hold
        A table with a broken row      | /subtraction-sample/differences | 1 of 2 scenarios broken
        A table with a skipped row     | /division-sample/quotients      | 1 of 2 scenarios skipped
        The index above one table      | /addition-sample                | All 2 scenarios hold
        The index above every class    | /                               | 1 of 6 scenarios broken, 1 skipped
        """)
    void states_on_an_html_page_how_many_of_its_scenarios_pass(String pageUrl, String verdict) {
        Document page = PublishedReport.pageOfRun(pageUrl, runOfEverySample(), workingDir);

        assertThat(page.select("p.verdict").text()).isEqualTo(verdict);
    }

    @DisplayName("Words the verdict of a page by its counts")
    @Description("""
            The worst outcome comes first. A scenario with a known issue failed as its test said it
            would.
            """)
    @TableTest("""
        Scenario                          | Passed | Broken | Known Issues | Skipped | Verdict?
        Several scenarios, all passed     | 4      | 0      | 0            | 0       | All 4 scenarios hold
        One scenario, passed              | 1      | 0      | 0            | 0       | 1 scenario holds
        One scenario, not passed          | 0      | 1      | 0            | 0       | 1 of 1 scenario broken
        Skipped beside passed             | 3      | 0      | 0            | 1       | 1 of 4 scenarios skipped
        Known issue beside skipped        | 2      | 0      | 1            | 1       | 1 of 4 scenarios with a known issue, 1 skipped
        Broken beside every other outcome | 1      | 1      | 1            | 1       | 1 of 4 scenarios broken, 1 with a known issue, 1 skipped
        """)
    void words_the_verdict_of_a_page_by_its_counts(
            int passed, int broken, int knownIssues, int skipped, String verdict) {
        Map<String, Integer> status = Map.of(
                "total", passed + broken + knownIssues + skipped,
                "passed", passed,
                "broken", broken,
                "knownIssues", knownIssues,
                "skipped", skipped);

        String page =
                new TemplateEngine().renderIndex(BuiltInFormat.HTML, Map.of("title", "Rounding", "status", status));

        assertThat(Jsoup.parse(page).select("p.verdict").text()).isEqualTo(verdict);
    }

    @DisplayName("Says nothing about a page where no scenario ran")
    @Description("""
            A verdict comes from rows that ran. Some tables carry no row results, because the
            reporter took the output from a file and never saw the run. A page built from such a
            table states nothing at all. It does not claim that every scenario holds.

            These two rows read a second report, of one class, com.example.orders.OrderTest. Its
            table items carries no results.
            """)
    @TableTest("""
        Scenario                     | Page URL          | Verdict?
        A table page with no results | /order-test/items | ''
        The index page above it      | /order-test       | ''
        """)
    void says_nothing_about_a_page_where_no_scenario_ran(String pageUrl, String verdict) {
        Document page = PublishedReport.pageAt(pageUrl, List.of("com.example.orders.OrderTest#items"), workingDir);

        assertThat(page.select("p.verdict").text()).isEqualTo(verdict);
    }

    private Path runOfEverySample() {
        return SampleRun.outputFor(
                List.of(AdditionSample.class, SubtractionSample.class, DivisionSample.class), workingDir);
    }

    /**
     * Run only through {@link SampleRun} — a static nested class is not picked up by the
     * surrounding test run, so it publishes no page of its own.
     */
    @ExtendWith(TableTestPublisher.class)
    static class AdditionSample {

        @TableTest("""
            Scenario          | Augend | Addend | Sum?
            Two whole numbers | 2      | 3      | 5
            Adding nothing    | 7      | 0      | 7
            """)
        void sums(int augend, int addend, int sum) {
            assertThat(augend + addend).isEqualTo(sum);
        }
    }

    /** The second row claims the wrong answer deliberately, so the run records a real failure. */
    @ExtendWith(TableTestPublisher.class)
    static class SubtractionSample {

        @TableTest("""
            Scenario          | Minuend | Subtrahend | Difference?
            Two whole numbers | 5       | 3          | 2
            A wrong answer    | 9       | 4          | 6
            """)
        void differences(int minuend, int subtrahend, int difference) {
            assertThat(minuend - subtrahend).isEqualTo(difference);
        }
    }

    /** An assumption skips the row with a divisor of zero, so the run records a skipped scenario. */
    @ExtendWith(TableTestPublisher.class)
    static class DivisionSample {

        @TableTest("""
            Scenario          | Dividend | Divisor | Quotient?
            Two whole numbers | 6        | 3       | 2
            A divisor of zero | 6        | 0       | 0
            """)
        void quotients(int dividend, int divisor, int quotient) {
            assumeTrue(divisor != 0, "No quotient for a divisor of zero");
            assertThat(dividend / divisor).isEqualTo(quotient);
        }
    }
}
