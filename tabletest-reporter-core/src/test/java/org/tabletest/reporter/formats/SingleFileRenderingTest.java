package org.tabletest.reporter.formats;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.support.HtmlValidator;
import org.tabletest.reporter.support.PublishedReport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.tabletest.reporter.BuiltInFormat.HTML;

/**
 * The single-file mode rules, over a report of one class with two tables. {@link PublishedReport}
 * generates it in either mode, so a rule can contrast what each one writes.
 */
@DisplayName("Single-file mode")
@Description("""
        A report is normally a directory of pages. Single-file mode writes it as one
        self-contained HTML file instead. You can mail that file, attach it to a build, or open it
        from a memory stick with nothing beside it.

        The rules below read a report of one test class,
        org.example.CalendarTest, with two tables: leapYear and monthLength.
        """)
class SingleFileRenderingTest {

    /** The report the rules below are read off. */
    private static final List<String> PUBLISHED_TABLES =
            List.of("org.example.CalendarTest#leapYear", "org.example.CalendarTest#monthLength");

    @TempDir
    Path workingDir;

    @DisplayName("Writes one file where the default writes a tree")
    @Description("""
            The default report writes one page per index and one per table. It writes the search index
            as a script beside them, the list of pages for a site's build, and the look tokens for a
            site's own pages. Single-file mode writes index.html and nothing else. That one file
            holds the same report, with every page and the search index inside it.
            """)
    @TableTest("""
        Scenario           | Single file | Files written?
        The default report | false       | ['calendar-test/index.html', 'calendar-test/leap-year.html', 'calendar-test/month-length.html', 'index.html', 'tabletest-pages.json', 'tabletest-search-index.js', 'tabletest-tokens.css']
        Single-file mode   | true        | ['index.html']
        """)
    void writesOneFileWhereTheDefaultWritesATree(boolean singleFile, List<String> filesWritten) {
        Path output = PublishedReport.outputOf("html", singleFile, PUBLISHED_TABLES, workingDir);

        assertThat(PublishedReport.filesIn(output)).isEqualTo(filesWritten);
    }

    @DisplayName("Inlines everything the one file would otherwise reach for")
    @Description("""
            The file holds everything the report needs. It links no stylesheet and no script. It
            fetches no address. The default report writes the search index as a script beside the
            pages. This file holds that index inside it. The file therefore works offline, and it
            survives a move on its own.
            """)
    @TableTest("""
        Scenario                           | Text                          | Found in the file?
        An insecure address                | 'http://'                     | false
        A secure address                   | 'https://'                    | false
        A linked script                    | '<script src='                | false
        The search index as a sibling file | 'tabletest-search-index.js'   | false
        The search index, inlined          | 'window.TableTestSearchIndex' | true
        """)
    void reachesForNothingOutsideItself(String text, boolean foundInTheFile) {
        assertThat(singleFileText().contains(text)).isEqualTo(foundInTheFile);
    }

    @DisplayName("Turns every table into a section the report's own links point at")
    @Description("""
            Each table has a page of its own in the default report. Here it becomes a section of the
            one file, named after the path it had. The sidebar and the search results point at that
            name as an anchor in the page. Navigation that crossed files in the default report
            therefore scrolls inside this one.
            """)
    @TableTest("""
        Scenario         | Page URL                    | Section holding the table?  | Link to it from the sidebar?
        The first table  | /calendar-test/leap-year    | calendar-test__leap-year    | #calendar-test__leap-year
        The second table | /calendar-test/month-length | calendar-test__month-length | #calendar-test__month-length
        """)
    void becomesASectionTheReportsOwnLinksPointAt(String pageUrl, String section, String link) {
        assertThat(PublishedReport.pageAt(pageUrl, PUBLISHED_TABLES, workingDir).select("table"))
                .isNotEmpty();

        Document singleFile = singleFilePage();

        assertThat(singleFile.select("section#" + section + " table")).isNotEmpty();
        assertThat(singleFile.select("aside.sidebar a.nav-row.table").eachAttr("href"))
                .contains(link);
    }

    @DisplayName("Gives each section an anchor of its own")
    @Description("""
            The anchors of all the sections are in one page, beside the names that the page uses itself:
            top for its start, and a name for each control, such as search-results. In the default report,
            a nested class and a table can share a name, because the class has a folder and the table has a
            file. Here they need two anchors. The rows give the sections in the order of the page.
            """)
    @TableTest("""
        Scenario                                | Published tables                                                        | Sections?                                                                      | Links in the sidebar?
        A name for each                         | ['shop.Order#totals', 'shop.Order$Items#count']                         | [order, order__totals, order__items, order__items__count]                      | ['#order', '#order__totals', '#order__items', '#order__items__count']
        A nested class with the name of a table | ['shop.Order#totals', 'shop.Order$Totals#count']                        | [order, order__totals, order__totals-1, order__totals__count]                  | ['#order', '#order__totals', '#order__totals-1', '#order__totals__count']
        A number that another table has         | ['shop.Order#totals', 'shop.Order#totals_1', 'shop.Order$Totals#count'] | [order, order__totals, order__totals-1, order__totals-2, order__totals__count] | ['#order', '#order__totals', '#order__totals-1', '#order__totals-2', '#order__totals__count']
        A class with the name of the start      | ['shop.Top#count']                                                      | [top-1, top__count]                                                            | ['#top-1', '#top__count']
        A class with the name of a control      | ['shop.SearchResults#count']                                            | [search-results-1, search-results__count]                                      | ['#search-results-1', '#search-results__count']
        """)
    void givesEachSectionAnAnchorOfItsOwn(List<String> publishedTables, List<String> sections, List<String> links) {
        Document singleFile = singleFilePageFor(publishedTables);

        assertThat(singleFile.select("section.report-section").eachAttr("id")).isEqualTo(sections);
        assertThat(singleFile.select("aside.sidebar .site-nav a.nav-row").eachAttr("href"))
                .containsExactlyElementsOf(links);
    }

    @DisplayName("Heads each section at its depth, and no deeper than six")
    @Description("""
            The one file carries the outline that the tree carried. Each section therefore takes
            a heading one level below the section it sits in. HTML stops at h6. A report deep enough to need an h7
            therefore holds its deepest sections at h6. The reporter writes no heading a browser does
            not know.

            The second class below keeps the report root shallow. The packages named in each row are
            then levels the reader walks down.
            """)
    @TableTest("""
        Scenario                      | Published tables                                                                | Section heading?
        The class in the root package | ['org.example.CalendarTest#leapYear', 'org.example.other.Trivia#facts']         | h3
        One package deeper            | ['org.example.a.CalendarTest#leapYear', 'org.example.other.Trivia#facts']       | h4
        Two packages deeper           | ['org.example.a.b.CalendarTest#leapYear', 'org.example.other.Trivia#facts']     | h5
        Three packages deeper         | ['org.example.a.b.c.CalendarTest#leapYear', 'org.example.other.Trivia#facts']   | h6
        Four packages deeper, past h6 | ['org.example.a.b.c.d.CalendarTest#leapYear', 'org.example.other.Trivia#facts'] | h6
        """)
    void headsASectionAtItsDepthAndNoDeeperThanSix(List<String> publishedTables, String sectionHeading) {
        assertThat(sectionHeadingOf(singleFilePageFor(publishedTables))).isEqualTo(sectionHeading);
    }

    @DisplayName("Offers single-file mode for HTML only")
    @Description("""
            The other two formats cannot be self-contained. An AsciiDoc or markdown page carries its
            structure in files and links, and not in one document. The reporter therefore refuses
            a request for a single file in either format. It never ignores the request. The
            message names the format the request asked for.
            """)
    @TableTest("""
        Scenario         | Format   | Error message?
        The one that can | html     |
        AsciiDoc cannot  | asciidoc | Single-file mode is currently supported only for the html format, not asciidoc
        Markdown cannot  | markdown | Single-file mode is currently supported only for the html format, not markdown
        """)
    void isOfferedForHtmlOnly(String format, String errorMessage) {
        Throwable thrown = catchThrowable(() -> PublishedReport.outputOf(format, true, PUBLISHED_TABLES, workingDir));

        assertThat(thrown == null ? null : thrown.getMessage()).isEqualTo(errorMessage);
    }

    /** The heading element the leap-year section is titled with, whatever its depth. */
    private static String sectionHeadingOf(Document singleFile) {
        Element title =
                singleFile.select("section[id$=__leap-year] > .section-title").first();
        return title == null ? null : title.tagName();
    }

    private String singleFileText() {
        return PublishedReport.textOf(singleFileOf(PUBLISHED_TABLES));
    }

    private Document singleFilePage() {
        return singleFilePageFor(PUBLISHED_TABLES);
    }

    private Document singleFilePageFor(List<String> publishedTables) {
        return HtmlValidator.parse(PublishedReport.textOf(singleFileOf(publishedTables)));
    }

    private Path singleFileOf(List<String> publishedTables) {
        return PublishedReport.outputOf("html", true, publishedTables, workingDir)
                .resolve("index" + HTML.extension());
    }

    /**
     * Conformance rather than a rule: the names that the page uses itself are in the template, and the
     * anchors are made in the code. A new control in the template fails here until the code knows it.
     */
    @Test
    void knows_each_id_that_the_page_uses_itself() {
        List<String> idsOfThePage =
                singleFilePage().select("[id]:not(section.report-section)").eachAttr("id");
        List<String> classesWithThoseNames =
                idsOfThePage.stream().map(id -> "shop." + id + "#count").toList();

        assertThat(idsOfThePage).contains("top", "search-results");
        assertThat(singleFilePageFor(classesWithThoseNames).select("[id]").eachAttr("id"))
                .doesNotHaveDuplicates();
    }

    /**
     * Conformance rather than a rule: a failing row and its message belong to the row-roles
     * feature, and the fixture has to declare the roles and results a real run would have
     * recorded. Kept here because it is the single-file assembly of them that is at stake — the
     * failures block must sit inside the section's own outline, never jump back up to an h2.
     */
    @Test
    void inlines_failing_verdict_and_broken_scenarios_for_failed_tables() throws IOException {
        Document doc = HtmlValidator.parse(Files.readString(generateFrom(failingFixture())));

        assertThat(doc.select("section.report-section.table.failed")).isNotEmpty();
        assertThat(doc.select("p.verdict.fail").text()).contains("1 of 2 scenarios broken");
        assertThat(doc.select("tr.failed-row")).isNotEmpty();
        assertThat(doc.select("section.failures details summary").text()).contains("1900 is not leap");
        assertThat(doc.select("section.failures pre").text()).contains("expected: <No> but was: <Yes>");
        assertThat(doc.select("h2:contains(Broken scenarios)")).isEmpty();
        assertThat(doc.select("section.failures > h6").text()).contains("Broken scenarios");
    }

    private Path generateFrom(Path inDir) throws IOException {
        Path outDir = Files.createTempDirectory(workingDir, "out");
        new org.tabletest.reporter.TableTestReporter().report(HTML, inDir, outDir, true);
        return outDir.resolve("index.html");
    }

    /** A tree deep enough to clamp the heading, with a table holding one broken scenario. */
    private Path failingFixture() throws IOException {
        Path inDir = Files.createDirectories(workingDir.resolve("in-failing"));
        Path classDir = Files.createDirectories(inDir.resolve("org.example.deep.a.b.c.CalendarCalculations"));
        Files.writeString(classDir.resolve("TABLETEST-calendar-calculations.yaml"), """
            "className": "org.example.deep.a.b.c.CalendarCalculations"
            "slug": "calendar-calculations"
            "title": "Calendar"
            "tableTests":
              - "path": "leapYear(int)/TABLETEST-leap-year-rules.yaml"
                "methodName": "leapYear"
                "slug": "leap-year-rules"
            """);
        Path leapDir = Files.createDirectories(classDir.resolve("leapYear(int)"));
        Files.writeString(leapDir.resolve("TABLETEST-leap-year-rules.yaml"), """
            "title": "Leap Year Rules"
            "headers":
              - "value": "Year"
              - "value": "Is Leap Year?"
                "roles": ["expectation"]
            "rows":
              - - "value": "2004"
                - "value": "Yes"
                  "roles": ["expectation", "passed"]
              - - "value": "1900"
                - "value": "Yes"
                  "roles": ["expectation", "failed"]
            "rowResults":
              - "rowIndex": 1
                "passed": true
                "displayName": "[1] 2004 is leap"
              - "rowIndex": 2
                "passed": false
                "displayName": "[2] 1900 is not leap"
                "errorMessage": "expected: <No> but was: <Yes>"
            """);

        Path triviaDir = Files.createDirectories(inDir.resolve("org.example.other.Trivia"));
        Files.writeString(triviaDir.resolve("TABLETEST-trivia.yaml"), """
            "className": "org.example.other.Trivia"
            "slug": "trivia"
            "title": "Trivia"
            "tableTests":
              - "path": "facts()/TABLETEST-facts.yaml"
                "methodName": "facts"
                "slug": "facts"
            """);
        Path factsDir = Files.createDirectories(triviaDir.resolve("facts()"));
        Files.writeString(factsDir.resolve("TABLETEST-facts.yaml"), """
            "title": "Facts"
            "headers":
              - "value": "Fact"
            "rows":
              - - "value": "Earth orbits the Sun"
            """);
        return inDir;
    }
}
