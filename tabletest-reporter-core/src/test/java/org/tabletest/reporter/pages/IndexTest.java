package org.tabletest.reporter.pages;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;
import org.tabletest.reporter.junit.TableTestPublisher;
import org.tabletest.reporter.support.PublishedReport;
import org.tabletest.reporter.support.RenderedPage;
import org.tabletest.reporter.support.SampleRun;

import java.lang.annotation.Annotation;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Index pages")
@Description("""
        Every level of the report has an index page listing what is under it, and the report opens
        on the root one.

        The first rule reads a report of two test classes in one package,
        com.example.orders.OrderTest and com.example.orders.ProductTest, with one table each. The
        root index therefore sits above two class pages, and each class page above one table.
        """)
public class IndexTest {

    /** The report the rule below is read off. */
    private static final List<String> PUBLISHED_TABLES =
            List.of("com.example.orders.OrderTest#items", "com.example.orders.ProductTest#price");

    @TempDir
    Path workingDir;

    @DisplayName("Links an index page to every page beneath it, nested as they are")
    @Description("""
            The list holds the whole subtree, and not the level below alone. One nesting level of
            the list is one level of the report.

            Each link takes the syntax of the format the reporter generates, and points at the file
            that format writes. The two text formats therefore list the same pages. An HTML index
            lists them too, and folds all but the top level away — the rule below states that.
            """)
    @TableTest("""
        Scenario            | Format   | Page URL    | Page content?
        The root index page | asciidoc | /           | ['= ++orders++', '', '* xref:./order-test/index.adoc[++order-test++]', '** xref:./order-test/items.adoc[++items++]', '* xref:./product-test/index.adoc[++product-test++]', '** xref:./product-test/price.adoc[++price++]']
        The root index page | markdown | /           | ['# orders', '', '* [order-test](./order-test/index.md)', '  * [items](./order-test/items.md)', '* [product-test](./product-test/index.md)', '  * [price](./product-test/price.md)']
        A class index page  | asciidoc | /order-test | ['= ++order-test++', '', '* xref:./items.adoc[++items++]']
        A class index page  | markdown | /order-test | ['# order-test', '', '* [items](./items.md)']
        """)
    void linksToEveryPageBeneathIt(String format, String pageUrl, @Lines List<String> pageContent) {
        assertThat(PublishedReport.linesAt(pageUrl, format, PUBLISHED_TABLES, workingDir))
                .isEqualTo(pageContent);
    }

    /** A deeper report, so a rule about folding has a level below the level below the top. */
    private static final List<String> NESTED_TABLES =
            List.of("com.example.orders.OrderTest#items", "com.example.orders.pricing.PricingTest#discounts");

    @DisplayName("Folds an HTML index page below its top level")
    @Description("""
            An index page holds every page under it, however deep. The top level alone is open.
            An entry that holds pages is a fold, so the reader opens the part they want. The
            publisher no longer chooses one depth for every reader. A folded entry stays in the
            page, so a browser search and a printed copy both reach it.

            These rows read the root index of a second, deeper report. That report holds two test
            classes: com.example.orders.OrderTest, whose table is items, and
            com.example.orders.pricing.PricingTest, whose table is discounts. The report root is
            the package orders, so its top level is order-test and pricing.
            """)
    @TableTest("""
        Scenario                       | Entry        | Behind a fold?
        A page at the top level        | order-test   | false
        A fold at the top level        | pricing      | false
        A table below a top-level page | items        | true
        A fold below a top-level fold  | pricing-test | true
        A table two levels down        | discounts    | true
        """)
    void folds_an_html_index_page_below_its_top_level(String entry, boolean behindAFold) {
        Document rootIndex = PublishedReport.pageAt("/", NESTED_TABLES, workingDir);

        assertThat(foldsAround(entryNamed(entry, rootIndex))).isEqualTo(behindAFold);
    }

    /** The entry's own row in the index body, which fails the rule outright if it was not written. */
    private static Element entryNamed(String entry, Document rootIndex) {
        return rootIndex.select("main a.nav-row").stream()
                .filter(row -> row.text().equals(entry))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The index page holds no entry named " + entry));
    }

    /**
     * Whether any fold around the entry is closed. A fold's own row is its summary and shows
     * whether that fold is open or closed, so the walk starts at the item the row sits in.
     */
    private static boolean foldsAround(Element row) {
        return row.closest("li.nav-item").parents().stream()
                .filter(parent -> parent.tagName().equals("details"))
                .anyMatch(parent -> !parent.hasAttr("open"));
    }

    @DisplayName("Heads a class page with the class's title and description")
    @Description("""
            A test class's @DisplayName becomes the title of its page. A class without one is
            titled after its simple name, split into words. A test class's @Description becomes
            the text under the title, and a class without one has no text there. Every format
            heads the page the same way.

            Each row reads the class index page of a report of one test class, with one table.
            """)
    @TableTest("""
        Scenario           | Test Class         | @DisplayName          | @Description                     | Format                     | Heading?              | Description?
        Neither annotation | OrderPlacementTest |                       |                                  | {html, markdown, asciidoc} | Order Placement Test  |
        Both annotations   | CheckoutTest       | Checking out a basket | Applies to a basket of any size. | {html, markdown, asciidoc} | Checking out a basket | Applies to a basket of any size.
        """)
    void headsAClassPageWithItsTitleAndDescription(
            String testClass,
            String displayName,
            String description,
            String format,
            String heading,
            String descriptionShown) {
        Class<?> sample = sampleDeclaring(testClass, displayName, description);
        List<String> page =
                PublishedReport.pageLinesOf(SampleRun.outputFor(sample, workingDir), format, null, true, workingDir);

        Element read = RenderedPage.asHtml(format, String.join("\n", page));
        assertThat(read.select("h1").text()).isEqualTo(heading);
        assertThat(descriptionOf(read, format)).isEqualTo(descriptionShown);
    }

    /** The sample class with this simple name and these annotations, so no row misstates its input. */
    private static Class<?> sampleDeclaring(String simpleName, String displayName, String description) {
        return Stream.of(OrderPlacementTest.class, CheckoutTest.class)
                .filter(sample -> sample.getSimpleName().equals(simpleName))
                .filter(sample ->
                        Objects.equals(displayName, annotation(sample, DisplayName.class, DisplayName::value)))
                .filter(sample ->
                        Objects.equals(description, annotation(sample, Description.class, Description::value)))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No sample class declares " + simpleName));
    }

    private static <A extends Annotation> String annotation(Class<?> sample, Class<A> type, Function<A, String> value) {
        A found = sample.getAnnotation(type);
        return found == null ? null : value.apply(found).strip();
    }

    /**
     * The text under the title. The HTML report marks it as the description; a converted text
     * page holds it as the first paragraph outside the list of pages.
     */
    private static String descriptionOf(Element page, String format) {
        Elements paragraphs = page.select(format.equals("html") ? "p.description" : "p");
        return paragraphs.stream()
                .filter(paragraph -> paragraph.closest("li") == null)
                .findFirst()
                .map(Element::text)
                .orElse(null);
    }

    /** Run only through {@link SampleRun}; a static nested class is not picked up by the surrounding run. */
    @ExtendWith(TableTestPublisher.class)
    static class OrderPlacementTest {

        @TableTest("""
            Value
            any
            """)
        void items(String value) {}
    }

    @DisplayName("Checking out a basket")
    @Description("Applies to a basket of any size.")
    @ExtendWith(TableTestPublisher.class)
    static class CheckoutTest {

        @TableTest("""
            Value
            any
            """)
        void items(String value) {}
    }
}
