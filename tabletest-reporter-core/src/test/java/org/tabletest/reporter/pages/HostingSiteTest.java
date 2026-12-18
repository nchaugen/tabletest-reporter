package org.tabletest.reporter.pages;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.support.PublishedPagesManifest;
import org.tabletest.reporter.support.PublishedReport;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The rules for a site that hosts the HTML report and adds its own chrome to every page, over a
 * report of one class with one table.
 */
@DisplayName("Hosting site")
@Description("""
        A site that hosts the HTML report can add its own navigation and its own look to every
        page, and so put the report among its other pages. It declares its stylesheets, its scripts,
        its mode button and its own HTML in the site section of the tabletest-reporter.yaml sidecar
        file. The reporter writes them into each page. Nothing has to change the pages after the
        reporter writes them.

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

    @DisplayName("Inserts the site's own HTML at the head and both ends of the body")
    @Description("""
            A site that wants plain HTML on every page, with no script to draw it, names a file for
            each place: head, header and footer. A static top bar or a footer of the site's own are
            the usual cases. The files sit beside the sidecar file, and the reporter inserts each
            one as written.

            A file that is named but not found leaves its place empty, and the build log carries a
            warning. The report still generates.
            """)
    @TableTest("""
        Scenario                    | Page Kind                   | Files Named            | Files Written          | End Of The Head? | Start Of The Body? | End Of The Body?
        All three named and written | {TABLE, INDEX, SINGLE_FILE} | [head, header, footer] | [head, header, footer] | head             | header             | footer
        A named file is missing     | TABLE                       | [head, header, footer] | [header]               |                  | header             |
        Nothing named               | TABLE                       | []                     | [head, header, footer] |                  |                    |
        """)
    void insertsTheSitesOwnHtml(
            HtmlPage pageKind,
            List<String> filesNamed,
            List<String> filesWritten,
            String endOfTheHead,
            String startOfTheBody,
            String endOfTheBody) {
        Map<String, String> files = filesWritten.stream()
                .collect(Collectors.toMap(place -> place + ".html", HostingSiteTest::markedElementFor));

        Document page = pageKind.open(includeSection(filesNamed), files, workingDir);

        assertThat(siteMarkOf(page.head().children().last())).isEqualTo(endOfTheHead);
        assertThat(siteMarkOf(page.body().children().first())).isEqualTo(startOfTheBody);
        assertThat(siteMarkOf(page.body().children().last())).isEqualTo(endOfTheBody);
    }

    @DisplayName("Fills in each page's own place in the site's HTML")
    @Description("""
            One file serves every page, and it can ask for three values the reporter fills in for
            each page. $root is the relative path from the page up to the report root, so a link
            in the file works from any depth. $path is the page's own path without its extension,
            and $id is the page's ID, so a script of the site can look the page up in its own data. Two
            dollar signs write one, for text that has to keep a word that starts with a dollar
            sign.
            """)
    @TableTest("""
        Scenario                | Page URL          | Written In The Header | On The Page?
        Report root, root page  | /                 | $root                 | ''
        Report root, table page | /order-test/items | $root                 | ../
        Page path, root page    | /                 | $path                 | ''
        Page path, class page   | /order-test       | $path                 | order-test
        Page path, table page   | /order-test/items | $path                 | order-test/items
        Page ID, table page     | /order-test/items | $id                   | com.example.orders.OrderTest#items
        A dollar sign kept      | /order-test/items | $$root                | $root
        """)
    void fillsInEachPagesOwnPlace(String pageUrl, String writtenInTheHeader, String onThePage) {
        Map<String, String> files = Map.of("header.html", "<nav data-site=\"header\">" + writtenInTheHeader + "</nav>");

        Document page = PublishedReport.pageWithSidecarAt(
                pageUrl, includeSection(List.of("header")), files, PUBLISHED_TABLES, workingDir);

        assertThat(page.select("nav[data-site=header]").text()).isEqualTo(onThePage);
    }

    @DisplayName("Marks each page with what it is and where it sits")
    @Description("""
            A script of the site reads the page it runs on from the html element: its kind, its
            ID and its path. The ID is how the site names the page in its own data. It comes from
            the test, so it stays the same when a title or a display name changes, and the page
            path does not. The path is the page's own path without its extension, the same in
            every format.
            """)
    @TableTest("""
        Scenario   | Page URL          | Kind?  | ID?                                | Path?
        Table page | /order-test/items | table  | com.example.orders.OrderTest#items | order-test/items
        Class page | /order-test       | suite  | com.example.orders.OrderTest       | order-test
        Root page  | /                 | folder | com.example.orders                 | ''
        """)
    void marksEachPageWithWhatItIsAndWhereItSits(String pageUrl, String kind, String id, String path) {
        Document page = PublishedReport.pageWithSidecarAt(pageUrl, "", PUBLISHED_TABLES, workingDir);

        Element html = page.selectFirst("html");
        assertThat(html.attr("data-page-kind")).isEqualTo(kind);
        assertThat(html.attr("data-page-id")).isEqualTo(id);
        assertThat(html.attr("data-page-path")).isEqualTo(path);
    }

    @DisplayName("Tells a site's script the way up to the report root")
    @Description("""
            A site often keeps links to its own pages relative to the report root, because it
            does not know the base path it will be served under. A script on a report page
            resolves those links against the address on the html element. It is the same address
            the reporter puts before a relative site stylesheet or script, and ./ at the root.
            A single-file report is all at the root.
            """)
    @TableTest("""
        Scenario           | Page        | Report Root?
        Table page         | TABLE       | ../
        Class page         | INDEX       | ../
        Root page          | ROOT        | ./
        Single-file report | SINGLE_FILE | ./
        """)
    void tellsASitesScriptTheWayUpToTheReportRoot(HtmlPage page, String reportRoot) {
        assertThat(page.open("", workingDir).selectFirst("html").attr("data-report-root"))
                .isEqualTo(reportRoot);
    }

    @DisplayName("Leaves an empty slot where a site's script adds links")
    @Description("""
            A site's script can add its own links to a page, such as the places in an app where a
            rule acts, or the guide pages that explain it. The reporter leaves an empty element
            for them and names it in data-site-slot. The script fills it with any markup, or with
            the link box the README publishes, which the report's stylesheet styles. An empty
            slot takes no space. The slot names and places are a contract: a new slot is a minor
            version, and a slot that goes or moves is a major version.
            """)
    @TableTest("""
        Scenario   | Page  | Slots?        | Place?
        Table page | TABLE | [page-links]  | end of the masthead
        Class page | INDEX | [page-links]  | end of the masthead
        Root page  | ROOT  | [index-links] | after the masthead
        """)
    void leavesAnEmptySlotWhereASitesScriptAddsLinks(HtmlPage page, List<String> slots, String place) {
        Document document = page.open("", workingDir);

        assertThat(document.select("[data-site-slot]").eachAttr("data-site-slot"))
                .isEqualTo(slots);
        assertThat(placeOf(document.selectFirst("[data-site-slot]"))).isEqualTo(place);
    }

    @DisplayName("Leaves the same slots in each part of a single-file report")
    @Description("""
            A single-file report holds every page as a section of one document, so each section
            has the slot its page would have. The top of the report stands for the root page.
            """)
    @TableTest("""
        Scenario          | Part              | Slot?       | Place?
        Table section     | order-test__items | page-links  | before the table
        Class section     | order-test        | page-links  | end of the section
        Top of the report | top               | index-links | after the masthead
        """)
    void leavesTheSameSlotsInEachPartOfASingleFileReport(String part, String slot, String place) {
        Element slotElement = slotOfPart(PublishedReport.singleFilePageOf("", PUBLISHED_TABLES, workingDir), part);

        assertThat(slotElement.attr("data-site-slot")).isEqualTo(slot);
        assertThat(placeOf(slotElement)).isEqualTo(place);
    }

    @DisplayName("Marks each section of a single-file report the same way")
    @Description("""
            A single-file report holds every page as a section of one document, so the section
            carries the attributes the html element carries on a page of its own.
            """)
    @TableTest("""
        Scenario      | Section Anchor    | Kind? | ID?                                | Path?
        Table section | order-test__items | table | com.example.orders.OrderTest#items | order-test/items
        Class section | order-test        | suite | com.example.orders.OrderTest       | order-test
        """)
    void marksEachSectionOfASingleFileReport(String sectionAnchor, String kind, String id, String path) {
        Document page = PublishedReport.singleFilePageOf("", PUBLISHED_TABLES, workingDir);

        Element section = page.getElementById(sectionAnchor);
        assertThat(section.attr("data-page-kind")).isEqualTo(kind);
        assertThat(section.attr("data-page-id")).isEqualTo(id);
        assertThat(section.attr("data-page-path")).isEqualTo(path);
    }

    @DisplayName("Lists each page with the file that opens it")
    @Description("""
            A site's build joins the report to its own pages, so it needs each page's file
            without knowing how the reporter names files. The reporter writes the list
            tabletest-pages.json at the report root, in every format. A single-file report is
            one file by promise, so it writes no list.
            """)
    @TableTest("""
        Scenario            | Format   | Single File | Page ID                            | File?
        Table page          | html     | false       | com.example.orders.OrderTest#items | order-test/items.html
        Class page          | html     | false       | com.example.orders.OrderTest       | order-test/index.html
        Root page           | html     | false       | com.example.orders                 | index.html
        Markdown table page | markdown | false       | com.example.orders.OrderTest#items | order-test/items.md
        AsciiDoc class page | asciidoc | false       | com.example.orders.OrderTest       | order-test/index.adoc
        """)
    void listsEachPageWithTheFileThatOpensIt(String format, boolean singleFile, String pageId, String file) {
        Path output = PublishedReport.outputOf(format, singleFile, PUBLISHED_TABLES, workingDir);

        assertThat(PublishedPagesManifest.entryFor(pageId, output).get("href")).isEqualTo(file);
    }

    @DisplayName("Names each page in the list as the page names itself")
    @Description("""
            The list gives each page the kind, the ID and the path its html element carries, and
            the title a reader sees. A site keys its own data on the ID, so a renamed test title
            moves the page's path and file but keeps the site's links to it.
            """)
    @TableTest("""
        Scenario   | Page ID                            | Kind?  | Path?            | Title?
        Table page | com.example.orders.OrderTest#items | table  | order-test/items | items
        Class page | com.example.orders.OrderTest       | suite  | order-test       | order-test
        Root page  | com.example.orders                 | folder | ''               | orders
        """)
    void namesEachPageInTheListAsThePageNamesItself(String pageId, String kind, String path, String title) {
        Path output = PublishedReport.outputOf("html", false, PUBLISHED_TABLES, workingDir);

        Map<String, Object> entry = PublishedPagesManifest.entryFor(pageId, output);
        assertThat(entry.get("kind")).isEqualTo(kind);
        assertThat(entry.get("path")).isEqualTo(path);
        assertThat(entry.get("title")).isEqualTo(title);
    }

    @DisplayName("Keeps a folder's ID when the report's root moves")
    @Description("""
            The report starts at the deepest package its test classes share, so a test class in a
            new package can move the start up and give every page a longer path. A folder's ID is
            its package, so a site's links to the folder still find it.
            """)
    @TableTest("""
        Scenario                   | Published Tables                                                             | Folder Path | ID?
        One package                | [com.example.orders.OrderTest#items]                                         | ''          | com.example.orders
        A second package beside it | [com.example.orders.OrderTest#items, com.example.products.ProductTest#price] | orders      | com.example.orders
        """)
    void keepsAFoldersIdWhenTheReportsRootMoves(List<String> publishedTables, String folderPath, String id) {
        Path output = PublishedReport.outputOf("html", false, publishedTables, workingDir);

        assertThat(PublishedPagesManifest.entryAt(folderPath, output).get("id")).isEqualTo(id);
    }

    @DisplayName("Writes the look tokens as a stylesheet a site can link")
    @Description("""
            A site can give its own pages the report's colours and type: it links
            tabletest-tokens.css from the report root. Each colour holds a light and a dark value,
            and takes the one that matches the colour scheme the site sets, so it follows the
            site's own mode button. The list of pages names the version of the token set, so a site
            can check it. A single-file report is one file by promise, and a Markdown or AsciiDoc
            report has no look of its own, so neither writes the file.
            """)
    @TableTest("""
        Scenario         | Format               | Single File | Tokens File?         | Token Set In The List?
        Default report   | html                 | false       | tabletest-tokens.css | 1
        Single-file mode | html                 | true        |                      |
        A text format    | {markdown, asciidoc} | false       |                      |
        """)
    void writesTheLookTokensAsAStylesheetASiteCanLink(
            String format, boolean singleFile, String tokensFile, Integer tokenSet) {
        Path output = PublishedReport.outputOf(format, singleFile, PUBLISHED_TABLES, workingDir);

        assertThat(tokensFileIn(output)).isEqualTo(tokensFile);
        assertThat(PublishedPagesManifest.tokenSetOf(output)).isEqualTo(tokenSet);
    }

    @DisplayName("Names the same tokens in the file as on each page")
    @Description("""
            The names are the contract of the token set: a name that goes or changes is a new set
            version and a major version of the reporter. A value can change in any release. Each
            page also keeps the names that 1.6.0 published without the prefix, for a site's rule
            that reads them, until 2.0.
            """)
    @TableTest("""
        Scenario  | Read From                             | Token Names?
        Token set | {TOKENS_FILE, TABLE_PAGE, INDEX_PAGE} | [--tt-paper, --tt-raised, --tt-ink, --tt-ink-soft, --tt-rule, --tt-rule-strong, --tt-accent, --tt-accent-wash, --tt-pass, --tt-fail, --tt-fail-wash, --tt-marker, --tt-shade, --tt-font-sans, --tt-font-mono]
        """)
    void namesTheSameTokensInTheFileAsOnEachPage(TokenSource readFrom, List<String> tokenNames) {
        assertThat(readFrom.tokenNames(workingDir)).isEqualTo(tokenNames);
    }

    @DisplayName("Follows the light or dark choice the theme contract records")
    @Description("""
            A page that keeps the reader's choice in the data-theme attribute on its html element,
            as the report's own pages do, gets the matching colours from the file. A page without
            the attribute takes the colour scheme its site sets, and the light colours when its
            site sets none.
            """)
    @TableTest("""
        Scenario           | Data Theme | Colour Scheme?
        Reader chose light | light      | light
        Reader chose dark  | dark       | dark
        """)
    void followsTheChoiceTheThemeContractRecords(String dataTheme, String colourScheme) {
        Path output = PublishedReport.outputOf("html", false, PUBLISHED_TABLES, workingDir);

        assertThat(colourSchemeFor(dataTheme, PublishedReport.textOf(output.resolve(TOKENS_FILE_NAME))))
                .isEqualTo(colourScheme);
    }

    /** Where a rule reads the token names: the tokens file, or the style of one kind of page. */
    enum TokenSource {
        TOKENS_FILE,
        TABLE_PAGE,
        INDEX_PAGE;

        List<String> tokenNames(Path workingDir) {
            return switch (this) {
                case TOKENS_FILE ->
                    tokensDeclaredIn(
                            PublishedReport.textOf(PublishedReport.outputOf("html", false, PUBLISHED_TABLES, workingDir)
                                    .resolve(TOKENS_FILE_NAME)));
                case TABLE_PAGE -> tokensDeclaredIn(rootBlockOf(HtmlPage.TABLE.open("", workingDir)));
                case INDEX_PAGE -> tokensDeclaredIn(rootBlockOf(HtmlPage.INDEX.open("", workingDir)));
            };
        }
    }

    private static final String TOKENS_FILE_NAME = "tabletest-tokens.css";

    /** The slot of one part of a single-file report: a section, or the masthead at the top. */
    private static Element slotOfPart(Document page, String part) {
        Element element = page.getElementById(part);
        Element slot = element.tagName().equals("section")
                ? element.selectFirst("[data-site-slot]")
                : element.nextElementSibling();
        assertThat(slot).as("no slot in %s", part).isNotNull();
        assertThat(slot.hasAttr("data-site-slot")).as("no slot after %s", part).isTrue();
        assertThat(slot.childNodeSize()).as("the slot in %s is not empty", part).isZero();
        return slot;
    }

    /** Where a slot sits, in the words of the rules above. */
    private static String placeOf(Element slot) {
        Element parent = slot.parent();
        Element before = slot.previousElementSibling();
        Element after = slot.nextElementSibling();
        if (parent.hasClass("masthead") && after == null) {
            return "end of the masthead";
        }
        if (before != null && before.hasClass("masthead")) {
            return "after the masthead";
        }
        if (after != null && after.hasClass("table-wrap")) {
            return "before the table";
        }
        if (parent.tagName().equals("section") && after == null) {
            return "end of the section";
        }
        return "elsewhere: after " + before + ", before " + after;
    }

    private static final Pattern TOKEN_DECLARATION = Pattern.compile("(--tt-[a-z-]+):");

    private static String tokensFileIn(Path output) {
        return PublishedReport.filesIn(output).contains(TOKENS_FILE_NAME) ? TOKENS_FILE_NAME : null;
    }

    /** The prefixed token names a stylesheet declares, each once, in the order it declares them. */
    private static List<String> tokensDeclaredIn(String stylesheet) {
        return TOKEN_DECLARATION
                .matcher(stylesheet)
                .results()
                .map(declaration -> declaration.group(1))
                .distinct()
                .toList();
    }

    /** The first :root block of the page's own style: the light palette and the type. */
    private static String rootBlockOf(Document page) {
        String style = page.selectFirst("head > style").data();
        int start = style.indexOf(":root {");
        return style.substring(start, style.indexOf('}', start));
    }

    /** The colour scheme the stylesheet sets for a page whose data-theme is the given value. */
    private static String colourSchemeFor(String dataTheme, String stylesheet) {
        Matcher rule = Pattern.compile(":root\\[data-theme=\"" + dataTheme + "\"]\\s*\\{\\s*color-scheme:\\s*([a-z]+);")
                .matcher(stylesheet);
        return rule.find() ? rule.group(1) : null;
    }

    /** The HTML documents the reporter can produce, each opened in the report above. */
    enum HtmlPage {
        TABLE,
        INDEX,
        ROOT,
        SINGLE_FILE;

        Document open(String sidecar, Path workingDir) {
            return open(sidecar, Map.of(), workingDir);
        }

        Document open(String sidecar, Map<String, String> files, Path workingDir) {
            return switch (this) {
                case TABLE ->
                    PublishedReport.pageWithSidecarAt(
                            "/order-test/items", sidecar, files, PUBLISHED_TABLES, workingDir);
                case INDEX ->
                    PublishedReport.pageWithSidecarAt("/order-test", sidecar, files, PUBLISHED_TABLES, workingDir);
                case ROOT -> PublishedReport.pageWithSidecarAt("/", sidecar, files, PUBLISHED_TABLES, workingDir);
                case SINGLE_FILE -> PublishedReport.singleFilePageOf(sidecar, files, PUBLISHED_TABLES, workingDir);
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

    /** A site section naming the file for each given place: head.html for head, and so on. */
    private static String includeSection(List<String> places) {
        return places.stream()
                .map(place -> "  " + place + ": " + place + ".html\n")
                .reduce("site:\n  url: /\n", String::concat);
    }

    /** One element per place, carrying the place's name, of a kind the place can hold. */
    private static String markedElementFor(String place) {
        return switch (place) {
            case "head" -> "<style data-site=\"head\"></style>";
            case "header" -> "<nav data-site=\"header\"></nav>";
            case "footer" -> "<footer data-site=\"footer\"></footer>";
            default -> throw new IllegalArgumentException("No place named " + place);
        };
    }

    /** The place an element of the site names, or null for an element the reporter wrote. */
    private static String siteMarkOf(Element element) {
        return element == null || !element.hasAttr("data-site") ? null : element.attr("data-site");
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
