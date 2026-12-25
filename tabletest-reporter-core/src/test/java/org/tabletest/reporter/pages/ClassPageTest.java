package org.tabletest.reporter.pages;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;
import org.tabletest.reporter.junit.TableTestPublisher;
import org.tabletest.reporter.support.AsciiDocValidator;
import org.tabletest.reporter.support.HtmlValidator;
import org.tabletest.reporter.support.MarkdownValidator;
import org.tabletest.reporter.support.PublishedPagesManifest;
import org.tabletest.reporter.support.PublishedReport;
import org.tabletest.reporter.support.PublishedSearchIndex;
import org.tabletest.reporter.support.SampleRun;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The rules for a report that writes one page for each test class, with the tables of the class on it. */
@DisplayName("One page for each class")
@Description("""
        A test class states the rules of one subject, often in several small tables. A project can
        have all the tables of a class on one page, so a reader meets the rules together. It says so
        in the tabletest-reporter.yaml file.

        A published table is written as the class that ran it and the method that holds it, in the
        order of the source.
        """)
class ClassPageTest {

    private static final String ONE_PAGE_PER_CLASS = "pagePer: class";

    @TempDir
    Path workingDir;

    @DisplayName("Writes one page for each class when the project asks")
    @Description("""
            A nested test class is a class too, so it has a page of its own.
            """)
    @TableTest("""
        Scenario           | tabletest-reporter.yaml | Format   | Published tables                                                               | Pages?
        Nothing asked      | {'', 'pagePer: table'}  | html     | ['pkg.OrderTest#totals', 'pkg.OrderTest#items', 'pkg.OrderTest$Empty#message'] | [index.html, order-test/index.html, order-test/totals.html, order-test/items.html, order-test/empty/index.html, order-test/empty/message.html]
        A page for a class | 'pagePer: class'        | html     | ['pkg.OrderTest#totals', 'pkg.OrderTest#items', 'pkg.OrderTest$Empty#message'] | [index.html, order-test/index.html, order-test/empty/index.html]
        A page for a class | 'pagePer: class'        | markdown | ['pkg.OrderTest#totals', 'pkg.OrderTest#items', 'pkg.OrderTest$Empty#message'] | [index.md, order-test/index.md, order-test/empty/index.md]
        A page for a class | 'pagePer: class'        | asciidoc | ['pkg.OrderTest#totals', 'pkg.OrderTest#items', 'pkg.OrderTest$Empty#message'] | [index.adoc, order-test/index.adoc, order-test/empty/index.adoc]
        """)
    void writesOnePageForEachClass(
            String sidecar, String format, @Lines List<String> publishedTables, @Lines List<String> pages) {
        Path report = PublishedReport.outputWithSidecar(format, sidecar, publishedTables, workingDir);

        assertThat(PublishedReport.filesIn(report))
                .filteredOn(file -> file.endsWith(".html") || file.endsWith(".md") || file.endsWith(".adoc"))
                .containsExactlyInAnyOrderElementsOf(pages);
    }

    @DisplayName("Keeps a nested class apart from a table with its name")
    @Description("""
            The class pkg.OrderTest has a table named totals and a nested class named Totals, and the
            nested class has the table sums. The page of a class is in a folder of its own, so the two can
            have one name, and neither gets a number. The links are those in the menu of the first page.
            """)
    @TableTest("""
        Scenario              | tabletest-reporter.yaml | Pages?                                                                                                                 | Links in the menu?
        A page for each class | 'pagePer: class'        | [index.html, order-test/index.html, order-test/totals/index.html]                                                      | [order-test/index.html, 'order-test/index.html#table-totals', order-test/totals/index.html, 'order-test/totals/index.html#table-sums']
        A page for each table | 'pagePer: table'        | [index.html, order-test/index.html, order-test/totals.html, order-test/totals/index.html, order-test/totals/sums.html] | [order-test/index.html, order-test/totals.html, order-test/totals/index.html, order-test/totals/sums.html]
        """)
    void keepsANestedClassApartFromATableWithItsName(
            String sidecar, @Lines List<String> pages, @Lines List<String> linksInTheMenu) {
        Path report = PublishedReport.outputWithSidecar(
                "html", sidecar, List.of("pkg.OrderTest#totals", "pkg.OrderTest$Totals#sums"), workingDir);

        assertThat(PublishedReport.filesIn(report))
                .filteredOn(file -> file.endsWith(".html"))
                .containsExactlyInAnyOrderElementsOf(pages);
        assertThat(pageAt(report, "index.html").select("#site-nav ul a.nav-row").eachAttr("href"))
                .isEqualTo(linksInTheMenu);
    }

    @DisplayName("Heads each table on a class page with its own title")
    @Description("""
            The title of the page names the subject, and the title of a table states its rule. The
            page therefore shows both, also for a class with one table. A list of the tables is of
            use only where there are several. The page links to a nested class, and does not hold
            its tables.
            """)
    @TableTest("""
        Scenario               | Published tables                                       | Headings?                                  | Tables listed at the top? | Classes linked?
        A class with one table | ['pkg.OrderTest#items']                                | ['h1 order-test', 'h2 items']              | []                        | []
        Several tables         | ['pkg.OrderTest#totals', 'pkg.OrderTest#items']        | ['h1 order-test', 'h2 totals', 'h2 items'] | [totals, items]           | []
        A nested class         | ['pkg.OrderTest#items', 'pkg.OrderTest$Empty#message'] | ['h1 order-test', 'h2 items']              | []                        | [empty]
        """)
    void headsEachTableWithItsTitle(
            @Lines List<String> publishedTables,
            @Lines List<String> headings,
            List<String> tablesListedAtTheTop,
            List<String> classesLinked) {
        Document page =
                PublishedReport.pageWithSidecarAt("/order-test", ONE_PAGE_PER_CLASS, publishedTables, workingDir);

        assertThat(page.select("main h1, main h2, main h3").stream()
                        .map(heading -> heading.tagName() + " " + heading.text()))
                .isEqualTo(headings);
        assertThat(page.select("main nav.toc a").eachText()).isEqualTo(tablesListedAtTheTop);
        assertThat(page.select("main > ul.nav-tree > li > details > summary a.nav-row")
                        .eachText())
                .isEqualTo(classesLinked);
    }

    @DisplayName("Puts the filter above the tables it filters")
    @Description("""
            Each row reads the page from top to bottom, below the title and the description of the
            class. The filter hides rows in every table of the page. With one table, the title of
            that table comes first, so the reader meets what the page states before a control.
            """)
    @TableTest("""
        Scenario               | Published tables                                | Page from top to bottom?
        A class with one table | ['pkg.OrderTest#items']                         | [title of items, filter, table]
        Several tables         | ['pkg.OrderTest#totals', 'pkg.OrderTest#items'] | [list of tables, filter, title of totals, table, title of items, table]
        """)
    void putsTheFilterAboveTheTables(@Lines List<String> publishedTables, @Lines List<String> fromTopToBottom) {
        Document page =
                PublishedReport.pageWithSidecarAt("/order-test", ONE_PAGE_PER_CLASS, publishedTables, workingDir);

        assertThat(page.select("main nav.toc, main .controls, main .section-title, main table").stream()
                        .map(ClassPageTest::partOfThePage))
                .isEqualTo(fromTopToBottom);
    }

    private static String partOfThePage(Element element) {
        return switch (element.tagName()) {
            case "nav" -> "list of tables";
            case "div" -> "filter";
            case "table" -> "table";
            default -> "title of " + element.text();
        };
    }

    @DisplayName("Links to a table at its place on the page of the class")
    @Description("""
            The report has one class, pkg.OrderTest, with the tables totals and items. Each row
            reads the link to totals. A link that stays on the page holds the place alone, so the
            browser does not load the page again.
            """)
    @TableTest("""
        Scenario                          | Where the link is    | Link to totals?
        The list on the page above        | LIST_OF_THE_PACKAGE  | ./order-test/index.html#table-totals
        The menu, on another page         | MENU_OF_THE_PACKAGE  | order-test/index.html#table-totals
        The menu, on the page itself      | MENU_OF_THE_CLASS    | '#table-totals'
        The list at the top of the page   | LIST_OF_THE_CLASS    | '#table-totals'
        A result of a search              | SEARCH               | order-test/index.html#table-totals
        The list of pages for other tools | TABLETEST_PAGES_JSON | order-test/index.html#table-totals
        """)
    void linksToATableOnTheClassPage(LinkPlace whereTheLinkIs, String linkToTotals) {
        Path report = PublishedReport.outputWithSidecar(
                "html", ONE_PAGE_PER_CLASS, List.of("pkg.OrderTest#totals", "pkg.OrderTest#items"), workingDir);

        assertThat(whereTheLinkIs.linkToTotals(report)).isEqualTo(linkToTotals);
        assertThat(pageAt(report, "order-test/index.html")
                        .select("#table-totals h2")
                        .text())
                .isEqualTo("totals");
    }

    @DisplayName("Writes the tables of a class below each other in a text page")
    @Description("""
            Each row reads the whole page of pkg.OrderTest. A table has a name in front of its title,
            so a link can lead to it. The page has no list of its tables, because a site generator
            makes one from the titles. A nested class has a page of its own, and the page links to it.
            """)
    @TableTest("""
        Scenario               | Format   | Published tables                                       | Page?
        A class with one table | markdown | ['pkg.OrderTest#items']                                | ['# order-test', '', '<a id="table-items"></a>', '', '## items', '', '| Value |', '| --- |', '| any |']
        Several tables         | markdown | ['pkg.OrderTest#totals', 'pkg.OrderTest#items']        | ['# order-test', '', '<a id="table-totals"></a>', '', '## totals', '', '| Value |', '| --- |', '| any |', '', '<a id="table-items"></a>', '', '## items', '', '| Value |', '| --- |', '| any |']
        A nested class         | markdown | ['pkg.OrderTest#items', 'pkg.OrderTest$Empty#message'] | ['# order-test', '', '* [empty](./empty/index.md)', '  * [message](./empty/index.md#table-message)', '', '<a id="table-items"></a>', '', '## items', '', '| Value |', '| --- |', '| any |']
        A class with one table | asciidoc | ['pkg.OrderTest#items']                                | ['= ++order-test++', '', '[#table-items]', '== ++items++', '', '[%header%autowidth,cols="1"]', '|===', '|++Value++', 'a|++any++', '', '|===']
        Several tables         | asciidoc | ['pkg.OrderTest#totals', 'pkg.OrderTest#items']        | ['= ++order-test++', '', '[#table-totals]', '== ++totals++', '', '[%header%autowidth,cols="1"]', '|===', '|++Value++', 'a|++any++', '', '|===', '', '[#table-items]', '== ++items++', '', '[%header%autowidth,cols="1"]', '|===', '|++Value++', 'a|++any++', '', '|===']
        A nested class         | asciidoc | ['pkg.OrderTest#items', 'pkg.OrderTest$Empty#message'] | ['= ++order-test++', '', '* xref:./empty/index.adoc[++empty++]', '** xref:./empty/index.adoc#table-message[++message++]', '', '[#table-items]', '== ++items++', '', '[%header%autowidth,cols="1"]', '|===', '|++Value++', 'a|++any++', '', '|===']
        """)
    void writesTheTablesOfAClassInATextPage(
            String format, @Lines List<String> publishedTables, @Lines List<String> page) {
        assertThat(PublishedReport.linesAt("/order-test", format, ONE_PAGE_PER_CLASS, publishedTables, workingDir))
                .isEqualTo(page);
    }

    @DisplayName("Links to a table on the class page from a text page")
    @Description("""
            The report has one class, pkg.OrderTest, with the tables totals and items. The list on
            the page above names the class and its tables.
            """)
    @TableTest("""
        Scenario              | tabletest-reporter.yaml | Format   | List on the page above?
        A page for each class | 'pagePer: class'        | markdown | ['* [order-test](./order-test/index.md)', '  * [totals](./order-test/index.md#table-totals)', '  * [items](./order-test/index.md#table-items)']
        A page for each class | 'pagePer: class'        | asciidoc | ['* xref:./order-test/index.adoc[++order-test++]', '** xref:./order-test/index.adoc#table-totals[++totals++]', '** xref:./order-test/index.adoc#table-items[++items++]']
        A page for each table | 'pagePer: table'        | markdown | ['* [order-test](./order-test/index.md)', '  * [totals](./order-test/totals.md)', '  * [items](./order-test/items.md)']
        A page for each table | 'pagePer: table'        | asciidoc | ['* xref:./order-test/index.adoc[++order-test++]', '** xref:./order-test/totals.adoc[++totals++]', '** xref:./order-test/items.adoc[++items++]']
        """)
    void linksToATableOnTheClassPageFromATextPage(
            String sidecar, String format, @Lines List<String> listOnThePageAbove) {
        assertThat(PublishedReport.linesAt(
                        "/", format, sidecar, List.of("pkg.OrderTest#totals", "pkg.OrderTest#items"), workingDir))
                .filteredOn(line -> line.strip().startsWith("*"))
                .isEqualTo(listOnThePageAbove);
    }

    @DisplayName("Refuses a page for anything but a table or a class")
    @TableTest("""
        Scenario         | tabletest-reporter.yaml | Error message?
        An unknown value | 'pagePer: package'      | "Invalid pagePer: 'package'. Expected 'table' or 'class'."
        """)
    void refusesAnUnknownPage(String sidecar, String errorMessage) {
        assertThatThrownBy(() ->
                        PublishedReport.outputWithSidecar("html", sidecar, List.of("pkg.OrderTest#items"), workingDir))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(errorMessage);
    }

    @Test
    void shouldShowTheDescriptionOfTheClassOnceAndOfEachTableUnderItsTitle() {
        Path report = PublishedReport.outputWithSidecar(
                "html", ONE_PAGE_PER_CLASS, SampleRun.outputFor(BasketTest.class, workingDir), workingDir);
        Document page = pageAt(report, "basket-test/index.html");

        assertThat(page.select("main p.description").eachText())
                .containsExactly("A basket of any size.", "Counts each item once.", "Leaves out the freight.");
        assertThat(page.select("header.masthead p.description").eachText()).containsExactly("A basket of any size.");
        assertThat(page.select("section.report-section").stream()
                        .map(section -> section.select("h2").text() + ": "
                                + section.select("p.description").text()))
                .containsExactlyInAnyOrder("Items: Counts each item once.", "Totals: Leaves out the freight.");
    }

    @Test
    void shouldStateTheResultOfATableOnlyWhereARowDoesNotHold() {
        Path report = PublishedReport.outputWithSidecar(
                "html", ONE_PAGE_PER_CLASS, SampleRun.outputFor(BasketTest.class, workingDir), workingDir);
        Document page = pageAt(report, "basket-test/index.html");

        assertThat(page.select("header.masthead p.verdict").text()).isEqualTo("1 of 3 scenarios broken");
        assertThat(page.select("section.report-section p.verdict").eachText())
                .containsExactly("1 of 2 scenarios broken");
        assertThat(page.select("section.report-section section.failures h3").eachText())
                .containsExactly("Broken scenarios");
    }

    @Test
    void shouldWriteTheDescriptionsAndTheBrokenRowsOfEachTableInAMarkdownPage() {
        String page = PublishedReport.textOf(basketReportIn("markdown").resolve("basket-test/index.md"));

        MarkdownValidator.assertValidMarkdown(page);
        assertThat(page.lines()
                        .filter(line -> !line.isBlank() && !line.startsWith("|"))
                        .toList())
                .startsWith(
                        "# Basket Test",
                        "A basket of any size.",
                        "<a id=\"table-items\"></a>",
                        "## Items",
                        "Counts each item once.",
                        "<a id=\"table-totals\"></a>",
                        "## Totals",
                        "Leaves out the freight.",
                        "### Failed Rows");
    }

    @Test
    void shouldWriteTheDescriptionsAndTheBrokenRowsOfEachTableInAnAsciiDocPage() {
        String page = PublishedReport.textOf(basketReportIn("asciidoc").resolve("basket-test/index.adoc"));

        assertThat(AsciiDocValidator.sectionsIn(page))
                .containsExactly("table-items: Items", "table-totals: Totals", "_failed_rows: Failed Rows");
        assertThat(page)
                .containsSubsequence("A basket of any size.", "Counts each item once.", "Leaves out the freight.");
    }

    private Path basketReportIn(String format) {
        return PublishedReport.outputWithSidecar(
                format, ONE_PAGE_PER_CLASS, SampleRun.outputFor(BasketTest.class, workingDir), workingDir);
    }

    private static Document pageAt(Path report, String file) {
        return HtmlValidator.parse(PublishedReport.textOf(report.resolve(file)));
    }

    /** A place where a reader or a tool meets a link to a table. */
    enum LinkPlace {
        LIST_OF_THE_PACKAGE,
        MENU_OF_THE_PACKAGE,
        MENU_OF_THE_CLASS,
        LIST_OF_THE_CLASS,
        SEARCH,
        TABLETEST_PAGES_JSON;

        String linkToTotals(Path report) {
            return switch (this) {
                case LIST_OF_THE_PACKAGE -> hrefIn(report, "index.html", "main a.nav-row");
                case MENU_OF_THE_PACKAGE -> hrefIn(report, "index.html", "#site-nav a.nav-row");
                case MENU_OF_THE_CLASS -> hrefIn(report, "order-test/index.html", "#site-nav a.nav-row");
                case LIST_OF_THE_CLASS -> hrefIn(report, "order-test/index.html", "main nav.toc a");
                case SEARCH -> text(PublishedSearchIndex.entryTitled("totals", report), "path");
                case TABLETEST_PAGES_JSON ->
                    text(PublishedPagesManifest.entryFor("pkg.OrderTest#totals", report), "href");
            };
        }

        private static String hrefIn(Path report, String file, String links) {
            return pageAt(report, file).select(links).stream()
                    .filter(link -> link.text().equals("totals"))
                    .map((Element link) -> link.attr("href"))
                    .findFirst()
                    .orElse(null);
        }

        private static String text(Map<String, Object> entry, String key) {
            return (String) entry.get(key);
        }
    }

    /** Run only through {@link SampleRun}; a static nested class is not picked up by the surrounding run. */
    @Description("A basket of any size.")
    @ExtendWith(TableTestPublisher.class)
    static class BasketTest {

        @DisplayName("Items")
        @Description("Counts each item once.")
        @TableTest("""
            Items | Count?
            1     | 1
            """)
        void items(int items, int count) {
            assertThat(items).isEqualTo(count);
        }

        @DisplayName("Totals")
        @Description("Leaves out the freight.")
        @TableTest("""
            Price | Total?
            1     | 1
            2     | 3
            """)
        void totals(int price, int total) {
            assertThat(price).isEqualTo(total);
        }
    }
}
