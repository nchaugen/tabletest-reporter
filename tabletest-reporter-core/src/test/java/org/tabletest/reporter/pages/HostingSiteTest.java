package org.tabletest.reporter.pages;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.support.PublishedReport;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rules for a site that hosts the HTML report and adds its own chrome to every page, over a
 * report of one class with one table.
 */
@DisplayName("Hosting site")
@Description("""
        A site that hosts the HTML report can add its own navigation and its own look to every
        page, and so put the report among its other pages. It declares its stylesheets, its scripts
        and its mode button in the site section of the tabletest-reporter.yaml sidecar file. The
        reporter writes the tags. Nothing has to change the pages after the reporter writes them.

        The rules below read a report of one test class, com.example.orders.OrderTest, whose only
        table is items. That report is three pages deep: the package orders, the class page
        order-test, and the table page items. Markdown and AsciiDoc pages carry none of this,
        because a site generator builds their chrome itself.
        """)
class HostingSiteTest {

    /** The report every rule below is read off. */
    private static final List<String> PUBLISHED_TABLES = List.of("com.example.orders.OrderTest#items");

    @TempDir
    Path workingDir;

    @DisplayName("Loads the site's stylesheets and scripts after the reporter's own")
    @Description("""
            Each stylesheet comes after the reporter's own style, so a rule of the site wins over a
            rule of the reporter. Each script comes last in the page, after the reporter's scripts,
            so the page is complete when a script of the site runs. Both keep the order the site
            declares them in.
            """)
    @TableTest("""
        Scenario             | Page Kind                   | Stylesheets                | Scripts                  | Stylesheets After The Reporter's? | Scripts Last In The Page?
        Two of each declared | {TABLE, INDEX, SINGLE_FILE} | [/site/b.css, /site/a.css] | [/site/b.js, /site/a.js] | [/site/b.css, /site/a.css]        | [/site/b.js, /site/a.js]
        Nothing declared     | {TABLE, INDEX, SINGLE_FILE} | []                         | []                       | []                                | []
        """)
    void loadsTheSiteAssetsAfterTheReportersOwn(
            HtmlPage pageKind,
            List<String> stylesheets,
            List<String> scripts,
            List<String> stylesheetsAfterTheReporters,
            List<String> scriptsLastInThePage) {
        Document page = pageKind.open(siteSection(stylesheets, scripts, null), workingDir);

        assertThat(stylesheetsAfterTheReporterStyle(page)).isEqualTo(stylesheetsAfterTheReporters);
        assertThat(scriptsThatEndThePage(page)).isEqualTo(scriptsLastInThePage);
    }

    @DisplayName("Resolves a relative site address against the report root")
    @Description("""
            A site writes one address for a file, and every page loads that file, however deep the
            page sits. An address with a scheme, or one that starts with a slash, reaches the page
            as written, so a site can serve its files from anywhere.
            """)
    @TableTest("""
        Scenario             | Page URL          | Declared Address                    | Loaded From?
        Relative, root page  | /                 | ../site/site.js                     | ../site/site.js
        Relative, table page | /order-test/items | ../site/site.js                     | ../../site/site.js
        Root-relative        | /order-test/items | /site/site.js                       | /site/site.js
        Absolute             | /order-test/items | 'https://atlas.example.org/site.js' | 'https://atlas.example.org/site.js'
        Scheme-relative      | /order-test/items | //atlas.example.org/site.js         | //atlas.example.org/site.js
        """)
    void resolvesARelativeSiteAddressAgainstTheReportRoot(String pageUrl, String declaredAddress, String loadedFrom) {
        String sidecar = siteSection(List.of(declaredAddress), List.of(declaredAddress), null);
        Document page = PublishedReport.pageWithSidecarAt(pageUrl, sidecar, PUBLISHED_TABLES, workingDir);

        assertThat(stylesheetsAfterTheReporterStyle(page)).containsExactly(loadedFrom);
        assertThat(scriptsThatEndThePage(page)).containsExactly(loadedFrom);
    }

    @DisplayName("Leaves out the mode button when the site brings its own")
    @Description("""
            A site with a light and dark button of its own declares themeToggle false. The
            reporter's button then leaves every page, and the page still applies the mode the
            reader chose last. The contract between the two buttons is the data-theme attribute on
            the html element, light or dark, and the tabletest-theme key in the browser's local
            storage. Without the attribute, a page follows the mode of the reader's system.
            """)
    @TableTest("""
        Scenario                | Page Kind                   | Theme Toggle | Mode Button? | Applies The Stored Mode?
        Nothing declared        | {TABLE, INDEX, SINGLE_FILE} |              | true         | true
        Site has its own button | {TABLE, INDEX, SINGLE_FILE} | false        | false        | true
        """)
    void leavesOutTheModeButtonWhenTheSiteBringsItsOwn(
            HtmlPage pageKind, Boolean themeToggle, boolean modeButton, boolean appliesTheStoredMode) {
        Document page = pageKind.open(siteSection(List.of(), List.of(), themeToggle), workingDir);

        assertThat(page.select("#theme-toggle").isEmpty()).isEqualTo(!modeButton);
        assertThat(page.select("script").html().contains("localStorage.getItem(\"tabletest-theme\")"))
                .isEqualTo(appliesTheStoredMode);
    }

    /** The three HTML documents the reporter can produce, each opened in the report above. */
    enum HtmlPage {
        TABLE,
        INDEX,
        SINGLE_FILE;

        Document open(String sidecar, Path workingDir) {
            return switch (this) {
                case TABLE ->
                    PublishedReport.pageWithSidecarAt("/order-test/items", sidecar, PUBLISHED_TABLES, workingDir);
                case INDEX -> PublishedReport.pageWithSidecarAt("/order-test", sidecar, PUBLISHED_TABLES, workingDir);
                case SINGLE_FILE -> PublishedReport.singleFilePageOf(sidecar, PUBLISHED_TABLES, workingDir);
            };
        }
    }

    private static String siteSection(List<String> stylesheets, List<String> scripts, Boolean themeToggle) {
        StringBuilder sidecar = new StringBuilder("site:\n");
        sidecar.append("  stylesheets: ").append(yamlList(stylesheets)).append('\n');
        sidecar.append("  scripts: ").append(yamlList(scripts)).append('\n');
        if (themeToggle != null) {
            sidecar.append("  themeToggle: ").append(themeToggle).append('\n');
        }
        return sidecar.toString();
    }

    private static String yamlList(List<String> addresses) {
        return addresses.stream()
                .map(address -> "\"" + address + "\"")
                .reduce((left, right) -> left + ", " + right)
                .map(joined -> "[" + joined + "]")
                .orElse("[]");
    }

    /** The stylesheet links that follow the reporter's own style element in the head. */
    private static List<String> stylesheetsAfterTheReporterStyle(Document page) {
        return page.select("head > style ~ link[rel=stylesheet]").eachAttr("href");
    }

    /** The external scripts at the very end of the body, after the last script of the reporter's own. */
    private static List<String> scriptsThatEndThePage(Document page) {
        List<String> sources = new ArrayList<>();
        Element element = page.body().children().last();
        while (element != null && element.tagName().equals("script") && element.hasAttr("src")) {
            sources.add(0, element.attr("src"));
            element = element.previousElementSibling();
        }
        return sources;
    }
}
